package com.novacore.shared.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Tâches planifiées (purges, échéances). Désactivables avec {@code novacore.scheduling.enabled=false}. */
@Configuration(proxyBeanMethods = false)
@EnableScheduling
@ConditionalOnProperty(name = "novacore.scheduling.enabled", havingValue = "true", matchIfMissing = true)
class SchedulingConfig {

}
