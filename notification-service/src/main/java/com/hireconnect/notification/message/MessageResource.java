package com.hireconnect.notification.message;

import com.hireconnect.notification.config.AuthenticatedUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/notifications/messages")
@Tag(name = "Messages", description = "Candidate-Recruiter direct messaging APIs")
public class MessageResource {

    private final MessageService messageService;

    public MessageResource(MessageService messageService) {
        this.messageService = messageService;
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('RECRUITER', 'CANDIDATE')")
    @Operation(summary = "Send a message to another user", operationId = "sendMessage")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Message sent successfully"),
            @ApiResponse(responseCode = "400", description = "Validation error"),
            @ApiResponse(responseCode = "401", description = "Not authenticated"),
            @ApiResponse(responseCode = "403", description = "Access denied")
    })
    public ResponseEntity<MessageResponse> sendMessage(
            @Parameter(hidden = true) Authentication authentication,
            @Valid @RequestBody MessageRequest request
    ) {
        AuthenticatedUser currentUser = currentUser(authentication);
        MessageResponse response = messageService.sendMessage(currentUser, request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(response.getId())
                .toUri();
        return ResponseEntity.created(location).body(response);
    }

    @GetMapping("/me")
    @PreAuthorize("hasAnyRole('RECRUITER', 'CANDIDATE')")
    @Operation(summary = "Get all messages for the current user (sent and received)", operationId = "getMyMessages")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Messages retrieved successfully"),
            @ApiResponse(responseCode = "401", description = "Not authenticated"),
            @ApiResponse(responseCode = "403", description = "Access denied")
    })
    public ResponseEntity<List<MessageResponse>> getMyMessages(
            @Parameter(hidden = true) Authentication authentication
    ) {
        AuthenticatedUser currentUser = currentUser(authentication);
        return ResponseEntity.ok(messageService.getMyMessages(currentUser));
    }

    @GetMapping("/conversation/{userId}")
    @PreAuthorize("hasAnyRole('RECRUITER', 'CANDIDATE')")
    @Operation(summary = "Get conversation between current user and another user", operationId = "getConversation")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Conversation retrieved successfully"),
            @ApiResponse(responseCode = "401", description = "Not authenticated"),
            @ApiResponse(responseCode = "403", description = "Access denied")
    })
    public ResponseEntity<List<MessageResponse>> getConversation(
            @Parameter(hidden = true) Authentication authentication,
            @PathVariable UUID userId
    ) {
        AuthenticatedUser currentUser = currentUser(authentication);
        return ResponseEntity.ok(messageService.getConversation(currentUser, userId));
    }

    @PatchMapping("/{id}/read")
    @PreAuthorize("hasAnyRole('RECRUITER', 'CANDIDATE')")
    @Operation(summary = "Mark a message as read (only the receiver can do this)", operationId = "markMessageAsRead")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Message marked as read"),
            @ApiResponse(responseCode = "400", description = "Message not found"),
            @ApiResponse(responseCode = "401", description = "Not authenticated"),
            @ApiResponse(responseCode = "403", description = "Not the receiver of this message")
    })
    public ResponseEntity<Void> markAsRead(
            @Parameter(hidden = true) Authentication authentication,
            @PathVariable Long id
    ) {
        AuthenticatedUser currentUser = currentUser(authentication);
        messageService.markAsRead(currentUser, id);
        return ResponseEntity.noContent().build();
    }

    private AuthenticatedUser currentUser(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof AuthenticatedUser user)) {
            throw new AccessDeniedException("Authenticated user context is missing");
        }
        return user;
    }
}
