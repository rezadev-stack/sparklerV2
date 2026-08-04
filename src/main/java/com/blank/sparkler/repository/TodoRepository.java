package com.blank.sparkler.repository;

import com.blank.sparkler.entity.Todo;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface TodoRepository extends JpaRepository<Todo, UUID> {

    List<Todo> findAllByOwnerKeycloakSubject(String ownerKeycloakSubject);

    Optional<Todo> findByIdAndOwnerKeycloakSubject(UUID id, String ownerKeycloakSubject);

    @Modifying
    @Query("UPDATE Todo t SET t.completed = :completed WHERE t.id = :id AND t.ownerKeycloakSubject = :ownerKeycloakSubject")
    int updateCompletionByIdAndOwner(UUID id, String ownerKeycloakSubject, boolean completed);
}
