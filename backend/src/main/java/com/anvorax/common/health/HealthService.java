package com.anvorax.common.health;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.sql.Statement;

import lombok.extern.slf4j.Slf4j;
import org.bson.Document;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.jdbc.datasource.DataSourceUtils;
import org.springframework.stereotype.Service;

import javax.sql.DataSource;

/**
 * Verifies that both datastores behind AnvoraX are reachable: the relational
 * database (accounts, follows, celebrity scoring) and MongoDB (content).
 *
 * <p>The relational message is read from the live JDBC metadata rather than
 * written as a constant. A hardcoded "connected to X" string keeps saying X
 * after somebody repoints the datasource, which is worse than no check at all —
 * it reports health for a database the app is not talking to.
 */
@Service
@Slf4j
public class HealthService {

	private final DataSource dataSource;
	private final MongoTemplate mongoTemplate;

	public HealthService(DataSource dataSource, MongoTemplate mongoTemplate) {
		this.dataSource = dataSource;
		this.mongoTemplate = mongoTemplate;
	}

	public DatabaseStatus checkPostgres() {
		Connection connection = DataSourceUtils.getConnection(dataSource);
		try (Statement statement = connection.createStatement();
				ResultSet resultSet = statement.executeQuery("SELECT 1")) {
			if (resultSet.next() && resultSet.getInt(1) == 1) {
				DatabaseMetaData meta = connection.getMetaData();
				return DatabaseStatus.up(meta.getDatabaseProductName(),
						"Connected to %s %s at %s".formatted(meta.getDatabaseProductName(),
								meta.getDatabaseProductVersion(), meta.getURL()));
			}
			return DatabaseStatus.down("PostgreSQL", "Query did not return expected result");
		} catch (Exception ex) {
			log.warn("PostgreSQL health check failed", ex);
			return DatabaseStatus.down("PostgreSQL", reasonOf(ex));
		} finally {
			DataSourceUtils.releaseConnection(connection, dataSource);
		}
	}

	public DatabaseStatus checkMongo() {
		try {
			Document response = mongoTemplate.getDb().runCommand(new Document("ping", 1));
			Object ok = response.get("ok");
			if (ok instanceof Number number && number.doubleValue() == 1.0d) {
				return DatabaseStatus.up("MongoDB", "Connected to MongoDB Atlas");
			}
			return DatabaseStatus.down("MongoDB", "Ping command did not return ok=1");
		} catch (Exception ex) {
			log.warn("MongoDB health check failed", ex);
			return DatabaseStatus.down("MongoDB", reasonOf(ex));
		}
	}

	/** Plenty of driver failures carry no message; the type is better than {@code null}. */
	private static String reasonOf(Exception ex) {
		return ex.getMessage() == null ? ex.getClass().getSimpleName() : ex.getMessage();
	}

	public DatabaseHealthReport checkAll() {
		return new DatabaseHealthReport(checkPostgres(), checkMongo());
	}

	public record DatabaseHealthReport(DatabaseStatus postgres, DatabaseStatus mongo) {
		public boolean allConnected() {
			return postgres.connected() && mongo.connected();
		}
	}

	public record DatabaseStatus(String database, boolean connected, String message) {
		public static DatabaseStatus up(String database, String message) {
			return new DatabaseStatus(database, true, message);
		}

		public static DatabaseStatus down(String database, String message) {
			return new DatabaseStatus(database, false, message);
		}
	}
}
