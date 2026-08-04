package com.blank.sparkler.controller;

import com.blank.sparkler.entity.Todo;
import com.blank.sparkler.service.TodoService;
import jakarta.validation.Valid;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/todos")
@RequiredArgsConstructor
public class TodoController {

    private final TodoService todoService;

    @Data
    public static class CompletionRequest {
        private Boolean completed;
    }

    @PostMapping
    public ResponseEntity<Todo> createTodo(
            @RequestBody @Valid Todo todo,
            @AuthenticationPrincipal Jwt jwt) {
        
        String ownerKeycloakSubject = jwt.getSubject();
        Todo created = todoService.createTodo(todo, ownerKeycloakSubject);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping
    public ResponseEntity<List<Todo>> getAllTodos(
            @AuthenticationPrincipal Jwt jwt) {
        
        String ownerKeycloakSubject = jwt.getSubject();
        List<Todo> todos = todoService.findAllByOwner(ownerKeycloakSubject);
        return ResponseEntity.ok(todos);
    }

    @GetMapping("/{id}")
    public ResponseEntity<Todo> getTodoById(
            @PathVariable UUID id,
            @AuthenticationPrincipal Jwt jwt) {
        
        String ownerKeycloakSubject = jwt.getSubject();
        Todo todo = todoService.findByIdAndOwner(id, ownerKeycloakSubject);
        return ResponseEntity.ok(todo);
    }

    @PutMapping("/{id}")
    public ResponseEntity<Todo> updateTodo(
            @PathVariable UUID id,
            @RequestBody @Valid Todo updatedTodo,
            @AuthenticationPrincipal Jwt jwt) {
        
        String ownerKeycloakSubject = jwt.getSubject();
        Todo todo = todoService.updateTodo(id, updatedTodo, ownerKeycloakSubject);
        return ResponseEntity.ok(todo);
    }

    @PatchMapping("/{id}/completion")
    public ResponseEntity<Todo> toggleCompletion(
            @PathVariable UUID id,
            @RequestBody @Valid CompletionRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        
        String ownerKeycloakSubject = jwt.getSubject();
        boolean completed = request.getCompleted() != null && request.getCompleted();
        Todo todo = todoService.toggleCompletion(id, completed, ownerKeycloakSubject);
        return ResponseEntity.ok(todo);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteTodo(
            @PathVariable UUID id,
            @AuthenticationPrincipal Jwt jwt) {
        
        String ownerKeycloakSubject = jwt.getSubject();
        todoService.deleteTodo(id, ownerKeycloakSubject);
        return ResponseEntity.noContent().build();
    }

    // Admin endpoints
    @GetMapping("/admin/all")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<Todo>> getAllTodosForAdmin() {
        List<Todo> todos = todoService.findAllForAdmin();
        return ResponseEntity.ok(todos);
    }

    @GetMapping("/admin/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Todo> getTodoByIdForAdmin(@PathVariable UUID id) {
        Todo todo = todoService.findByIdForAdmin(id);
        return ResponseEntity.ok(todo);
    }

    @PutMapping("/admin/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Todo> updateTodoForAdmin(
            @PathVariable UUID id,
            @RequestBody @Valid Todo updatedTodo) {
        Todo todo = todoService.updateTodoForAdmin(id, updatedTodo);
        return ResponseEntity.ok(todo);
    }

    @PatchMapping("/admin/{id}/completion")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Todo> toggleCompletionForAdmin(
            @PathVariable UUID id,
            @RequestBody @Valid CompletionRequest request) {
        boolean completed = request.getCompleted() != null && request.getCompleted();
        Todo todo = todoService.toggleCompletionForAdmin(id, completed);
        return ResponseEntity.ok(todo);
    }

    @DeleteMapping("/admin/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> deleteTodoForAdmin(@PathVariable UUID id) {
        todoService.deleteTodoForAdmin(id);
        return ResponseEntity.noContent().build();
    }
}
