package com.anvorax.common.storage;

import com.anvorax.common.content.MediaKinds;
import com.anvorax.common.exception.BusinessException;
import com.anvorax.common.model.MediaItem;
import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import jakarta.annotation.PostConstruct;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

/**
 * Cloudinary-backed storage that keeps the existing media contract intact:
 * uploads still return a storage key, and the rest of the app derives URLs
 * from that key without knowing which provider handled the bytes.
 */
@Service
@ConditionalOnProperty(name = "anvorax.storage.provider", havingValue = "cloudinary")
@Slf4j
public class CloudinaryStorageService implements StorageService {

	private final CloudinaryProperties properties;
	private final ObjectMapper objectMapper;
	private final UploadRules.SizeLimits limits;

	public CloudinaryStorageService(
			CloudinaryProperties properties,
			ObjectMapper objectMapper,
			@Value("${anvorax.storage.max-file-size-bytes:524288000}") long maxBytes,
			@Value("${anvorax.storage.max-image-bytes:15728640}") long maxImageBytes,
			@Value("${anvorax.storage.max-video-bytes:524288000}") long maxVideoBytes,
			@Value("${anvorax.storage.max-audio-bytes:52428800}") long maxAudioBytes) {
		this.properties = properties;
		this.objectMapper = objectMapper;
		this.limits = new UploadRules.SizeLimits(maxBytes, maxImageBytes, maxVideoBytes, maxAudioBytes);
	}

	@PostConstruct
	void validateConfiguration() {
		if (!StringUtils.hasText(properties.cloudName())
				|| !StringUtils.hasText(properties.apiKey())
				|| !StringUtils.hasText(properties.apiSecret())) {
			throw new IllegalStateException("Cloudinary storage is enabled but anvorax.storage.cloudinary is incomplete");
		}
		log.info("Media storage using Cloudinary cloud {}", properties.cloudName());
	}

	@Override
	public long maxBytesFor(MediaItem.Kind kind) {
		return limits.maxBytesFor(kind);
	}

	@Override
	public String store(MultipartFile file, String folder) {
		UploadRules.validate(file, limits);

		String resourceType = resourceType(MediaKinds.of(file.getOriginalFilename()));
		String publicId = UUID.randomUUID().toString().replace("-", "");
		String uploadFolder = "%s/%s".formatted(UploadRules.sanitiseFolderPath(folder), UploadRules.datePath());
		Map<String, String> signed = new TreeMap<>();
		signed.put("folder", uploadFolder);
		signed.put("public_id", publicId);
		signed.put("timestamp", String.valueOf(Instant.now().getEpochSecond()));

		UploadResponse response = readUploadResponse(sendMultipart(resourceType, signed, file));
		return keyOf(response.resourceType(), response.version(), response.format(), response.publicId());
	}

	@Override
	public String url(String key) {
		if (!StringUtils.hasText(key)) return null;
		CloudinaryAsset asset = parseKey(key);
		String extension = StringUtils.hasText(asset.format()) ? "." + asset.format() : "";
		return "https://res.cloudinary.com/%s/%s/upload/v%s/%s%s".formatted(
				properties.cloudName(), asset.resourceType(), asset.version(), asset.publicId(), extension);
	}

	@Override
	public void delete(String key) {
		if (!StringUtils.hasText(key)) return;
		CloudinaryAsset asset = parseKey(key);
		Map<String, String> params = new TreeMap<>();
		params.put("invalidate", "true");
		params.put("public_id", asset.publicId());
		params.put("timestamp", String.valueOf(Instant.now().getEpochSecond()));

		try {
			HttpURLConnection connection = openConnection("https://api.cloudinary.com/v1_1/%s/%s/destroy".formatted(
					properties.cloudName(), asset.resourceType()), "POST");
			writeForm(connection, withSignature(params), null);
			readBody(connection, true);
		} catch (IOException ex) {
			log.warn("Could not delete Cloudinary asset {}: {}", key, ex.getMessage());
		}
	}

	@Override
	public boolean exists(String key) {
		if (!StringUtils.hasText(key)) return false;
		HttpURLConnection connection = null;
		try {
			connection = openConnection(url(key), "HEAD");
			int status = connection.getResponseCode();
			return status >= 200 && status < 400;
		} catch (IOException ex) {
			return false;
		} finally {
			if (connection != null) connection.disconnect();
		}
	}

	private String sendMultipart(String resourceType, Map<String, String> signed, MultipartFile file) {
		String boundary = "----AnvoraXCloudinary" + UUID.randomUUID().toString().replace("-", "");
		try {
			HttpURLConnection connection = openConnection(
					"https://api.cloudinary.com/v1_1/%s/%s/upload".formatted(properties.cloudName(), resourceType),
					"POST");
			connection.setRequestProperty("Content-Type", "multipart/form-data; boundary=" + boundary);
			connection.setDoOutput(true);
			try (OutputStream output = new BufferedOutputStream(connection.getOutputStream())) {
				writeFormField(output, boundary, "api_key", properties.apiKey());
				writeFormField(output, boundary, "timestamp", signed.get("timestamp"));
				writeFormField(output, boundary, "folder", signed.get("folder"));
				writeFormField(output, boundary, "public_id", signed.get("public_id"));
				writeFormField(output, boundary, "signature", signatureOf(signed));
				writeFileField(output, boundary, file);
				writeEnd(output, boundary);
			}
			return readBody(connection, false);
		} catch (IOException ex) {
			throw new BusinessException(HttpStatus.BAD_GATEWAY, "CLOUDINARY_UPLOAD_FAILED",
					"Could not upload media to Cloudinary");
		}
	}

	private String readBody(HttpURLConnection connection, boolean swallowErrors) throws IOException {
		int status = connection.getResponseCode();
		InputStream stream = status >= 200 && status < 400 ? connection.getInputStream() : connection.getErrorStream();
		String body = stream == null ? "" : new String(stream.readAllBytes(), StandardCharsets.UTF_8);
		if (status >= 200 && status < 400) {
			return body;
		}
		if (swallowErrors) {
			return body;
		}
		String message = body;
		try {
			CloudinaryError error = objectMapper.readValue(body, CloudinaryError.class);
			if (error.error() != null && StringUtils.hasText(error.error().message())) {
				message = error.error().message();
			}
		} catch (Exception ignored) {
			// Fall back to the raw body when Cloudinary changes its error shape.
		}
		throw new BusinessException(HttpStatus.BAD_GATEWAY, "CLOUDINARY_REQUEST_FAILED", message);
	}

	private UploadResponse readUploadResponse(String body) {
		try {
			return objectMapper.readValue(body, UploadResponse.class);
		} catch (Exception ex) {
			throw new BusinessException(HttpStatus.BAD_GATEWAY, "CLOUDINARY_RESPONSE_INVALID",
					"Cloudinary returned an unexpected upload response");
		}
	}

	private HttpURLConnection openConnection(String target, String method) throws IOException {
		URL url = URI.create(target).toURL();
		HttpURLConnection connection = (HttpURLConnection) url.openConnection();
		connection.setRequestMethod(method);
		connection.setConnectTimeout(15_000);
		connection.setReadTimeout(60_000);
		return connection;
	}

	private Map<String, String> withSignature(Map<String, String> params) {
		Map<String, String> signed = new LinkedHashMap<>(params);
		signed.put("api_key", properties.apiKey());
		signed.put("signature", signatureOf(params));
		return signed;
	}

	private String signatureOf(Map<String, String> params) {
		String payload = params.entrySet().stream()
				.filter(entry -> StringUtils.hasText(entry.getValue()))
				.sorted(Map.Entry.comparingByKey())
				.map(entry -> entry.getKey() + "=" + entry.getValue())
				.reduce((left, right) -> left + "&" + right)
				.orElse("");
			try {
				MessageDigest digest = MessageDigest.getInstance("SHA-1");
				byte[] hashed = digest.digest((payload + properties.apiSecret()).getBytes(StandardCharsets.UTF_8));
				StringBuilder builder = new StringBuilder(hashed.length * 2);
				for (byte value : hashed) {
					builder.append(Character.forDigit((value >> 4) & 0xF, 16));
					builder.append(Character.forDigit(value & 0xF, 16));
				}
				return builder.toString();
			} catch (NoSuchAlgorithmException ex) {
				throw new IllegalStateException("SHA-1 is required but unavailable", ex);
			}
	}

	private void writeForm(HttpURLConnection connection, Map<String, String> params, MultipartFile file) throws IOException {
		connection.setDoOutput(true);
		connection.setRequestProperty("Content-Type", "application/x-www-form-urlencoded");
		String body = params.entrySet().stream()
				.map(entry -> encode(entry.getKey()) + "=" + encode(entry.getValue()))
				.reduce((left, right) -> left + "&" + right)
				.orElse("");
		try (OutputStream output = new BufferedOutputStream(connection.getOutputStream())) {
			output.write(body.getBytes(StandardCharsets.UTF_8));
			if (file != null) {
				output.flush();
			}
		}
	}

	private void writeFormField(OutputStream output, String boundary, String name, String value) throws IOException {
		writeLine(output, "--" + boundary);
		writeLine(output, "Content-Disposition: form-data; name=\"" + name + "\"");
		writeLine(output, "");
		writeLine(output, value);
	}

	private void writeFileField(OutputStream output, String boundary, MultipartFile file) throws IOException {
		writeLine(output, "--" + boundary);
		String fileName = StringUtils.hasText(file.getOriginalFilename()) ? file.getOriginalFilename() : "upload";
		writeLine(output,
				"Content-Disposition: form-data; name=\"file\"; filename=\"" + fileName.replace("\"", "") + "\"");
		writeLine(output, "Content-Type: " + (StringUtils.hasText(file.getContentType()) ? file.getContentType() : "application/octet-stream"));
		writeLine(output, "");
		try (InputStream input = new BufferedInputStream(file.getInputStream())) {
			input.transferTo(output);
		}
		writeLine(output, "");
	}

	private void writeEnd(OutputStream output, String boundary) throws IOException {
		writeLine(output, "--" + boundary + "--");
	}

	private void writeLine(OutputStream output, String value) throws IOException {
		output.write(value.getBytes(StandardCharsets.UTF_8));
		output.write("\r\n".getBytes(StandardCharsets.UTF_8));
	}

	private String encode(String value) {
		return value == null ? "" : java.net.URLEncoder.encode(value, StandardCharsets.UTF_8);
	}

	private String keyOf(String resourceType, Integer version, String format, String publicId) {
		return "cloudinary:%s:%d:%s:%s".formatted(resourceType, version, format == null ? "" : format, publicId);
	}

	private CloudinaryAsset parseKey(String key) {
		String[] parts = key.split(":", 5);
		if (parts.length != 5 || !"cloudinary".equals(parts[0])) {
			throw new BusinessException(HttpStatus.BAD_REQUEST, "INVALID_STORAGE_KEY", "Invalid storage key");
		}
		return new CloudinaryAsset(parts[1], Integer.parseInt(parts[2]), parts[3], parts[4]);
	}

	private String resourceType(MediaItem.Kind kind) {
		return switch (kind) {
			case IMAGE -> "image";
			case VIDEO, AUDIO -> "video";
			default -> "raw";
		};
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	private record UploadResponse(@JsonProperty("resource_type") String resourceType,
			@JsonProperty("version") Integer version, @JsonProperty("format") String format,
			@JsonProperty("public_id") String publicId) {
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	private record CloudinaryError(@JsonProperty("error") ErrorBody error) {
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	private record ErrorBody(@JsonProperty("message") @JsonAlias("error") String message) {
	}

	private record CloudinaryAsset(String resourceType, int version, String format, String publicId) {
	}
}