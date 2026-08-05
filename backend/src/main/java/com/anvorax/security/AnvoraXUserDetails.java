package com.anvorax.security;

import com.anvorax.user.entity.User;
import lombok.Getter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

@Getter
public class AnvoraXUserDetails implements UserDetails {

	private final transient User user;

	public AnvoraXUserDetails(User user) {
		this.user = user;
	}

	public UUID getId() {
		return user.getId();
	}

	@Override
	public Collection<? extends GrantedAuthority> getAuthorities() {
		return user.getRoles().stream()
				.map(role -> (GrantedAuthority) new SimpleGrantedAuthority(role.getName().name()))
				.toList();
	}

	public List<String> getRoleNames() {
		return user.getRoles().stream().map(role -> role.getName().name()).toList();
	}

	@Override
	public String getPassword() {
		return user.getPasswordHash();
	}

	@Override
	public String getUsername() {
		return user.getUsername();
	}

	@Override
	public boolean isAccountNonLocked() {
		return user.isActive();
	}

	@Override
	public boolean isEnabled() {
		return user.isActive();
	}
}
