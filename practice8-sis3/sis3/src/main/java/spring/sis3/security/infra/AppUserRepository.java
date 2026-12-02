package spring.sis3.security.infra;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.repository.Repository;

import java.util.Optional;

public interface AppUserRepository extends Repository<AppUserEntity, Long> {

    @EntityGraph(attributePaths = "roles")
    Optional<AppUserEntity> findByUsername(String username);
}
