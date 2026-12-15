package edu.lab18;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

interface Players extends JpaRepository<Player, Long> {
    Optional<Player> findByName(String name);
}
