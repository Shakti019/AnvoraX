package com.anvorax.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;
import org.springframework.data.mongodb.config.EnableMongoAuditing;

/**
 * Enables {@code @CreatedDate}/{@code @LastModifiedDate} population for both
 * datastores, backing {@code BaseEntity} and {@code BaseDocument}.
 */
@Configuration
@EnableJpaAuditing
@EnableMongoAuditing
public class JpaAuditingConfig {
}
