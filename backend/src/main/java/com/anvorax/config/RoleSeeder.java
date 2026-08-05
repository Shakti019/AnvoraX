package com.anvorax.config;

import com.anvorax.security.RoleName;
import com.anvorax.user.entity.Role;
import com.anvorax.user.repository.RoleRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Guarantees the RBAC vocabulary exists before the first registration lands.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class RoleSeeder implements ApplicationRunner {

	private final RoleRepository roleRepository;

	@Override
	@Transactional
	public void run(ApplicationArguments args) {
		for (RoleName name : RoleName.values()) {
			roleRepository.findByName(name).orElseGet(() -> {
				log.info("Seeding role {}", name);
				return roleRepository.save(new Role(name));
			});
		}
	}
}
