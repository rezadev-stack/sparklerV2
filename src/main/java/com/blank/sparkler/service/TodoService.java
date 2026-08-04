package com.blank.sparkler.service;

import com.blank.sparkler.entity.Todo;
import com.blank.sparkler.repository.TodoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class TodoService {

    private final TodoRepository todoRepository;

    @Transactional
    public Todo createTodo(Todo todo, String ownerKeycloakSubject) {
        todo.setOwnerKeycloakSubject(ownerKeycloakSubject);
        todo.setCompleted(false);
        todo.setCreatedAt(Instant.now());
        todo.setUpdatedAt(Instant.now());
        return todoRepository.save(todo);
    }

    @Transactional(readOnly = true)
    public List<Todo> findAllByOwner(String ownerKeycloakSubject) {
        return todoRepository.findAllByOwnerKeycloakSubject(ownerKeycloakSubject);
    }

    @Transactional(readOnly = true)
    public List<Todo> findAllForAdmin() {
        return todoRepository.findAll();
    }

    @Transactional(readOnly = true)
    public Todo findByIdAndOwner(UUID id, String ownerKeycloakSubject) {
        return todoRepository.findByIdAndOwnerKeycloakSubject(id, ownerKeycloakSubject)
            .orElseThrow(() -> new RuntimeException("Todo not found"));
    }

    @Transactional(readOnly = true)
    public Todo findByIdForAdmin(UUID id) {
        return todoRepository.findById(id)
            .orElseThrow(() -> new RuntimeException("Todo not found"));
    }

    @Transactional
    public Todo updateTodo(UUID id, Todo updatedTodo, String ownerKeycloakSubject) {
        Todo existingTodo = findByIdAndOwner(id, ownerKeycloakSubject);
        existingTodo.setTitle(updatedTodo.getTitle());
        existingTodo.setDescription(updatedTodo.getDescription());
        existingTodo.setDueAt(updatedTodo.getDueAt());
        existingTodo.setUpdatedAt(Instant.now());
        return todoRepository.save(existingTodo);
    }

    @Transactional
    public Todo updateTodoForAdmin(UUID id, Todo updatedTodo) {
        Todo existingTodo = findByIdForAdmin(id);
        existingTodo.setTitle(updatedTodo.getTitle());
        existingTodo.setDescription(updatedTodo.getDescription());
        existingTodo.setDueAt(updatedTodo.getDueAt());
        existingTodo.setUpdatedAt(Instant.now());
        return todoRepository.save(existingTodo);
    }

    @Transactional
    public Todo toggleCompletion(UUID id, boolean completed, String ownerKeycloakSubject) {
        int updated = todoRepository.updateCompletionByIdAndOwner(id, ownerKeycloakSubject, completed);
        if (updated == 0) {
            throw new RuntimeException("Todo not found");
        }
        return findByIdAndOwner(id, ownerKeycloakSubject);
    }

    @Transactional
    public Todo toggleCompletionForAdmin(UUID id, boolean completed) {
        Todo existingTodo = findByIdForAdmin(id);
        existingTodo.setCompleted(completed);
        existingTodo.setUpdatedAt(Instant.now());
        return todoRepository.save(existingTodo);
    }

    @Transactional
    public void deleteTodo(UUID id, String ownerKeycloakSubject) {
        Todo todo = findByIdAndOwner(id, ownerKeycloakSubject);
        todoRepository.delete(todo);
    }

    @Transactional
    public void deleteTodoForAdmin(UUID id) {
        todoRepository.deleteById(id);
    }
}
