package spring.sis1.shared.config;

import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.caffeine.CaffeineCacheManager;
import org.springframework.cache.transaction.TransactionAwareCacheManagerProxy;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;

/**
 * Caching with Caffeine: bounded (maximumSize) and expiring (expireAfterWrite), never the
 * unbounded default map. The cache manager is wrapped so that puts and evictions made inside a
 * transaction are applied only AFTER it commits. Without this, a reader could re-fill the cache
 * with the old row between the eviction and the commit.
 */
@Configuration
@EnableCaching
public class CacheConfig {

    public static final String COURSES = "courses";

    @Bean
    public CacheManager cacheManager() {
        CaffeineCacheManager manager = new CaffeineCacheManager(COURSES);
        manager.setCaffeine(Caffeine.newBuilder()
                .maximumSize(500)
                .expireAfterWrite(Duration.ofMinutes(10)));
        return new TransactionAwareCacheManagerProxy(manager);
    }
}
