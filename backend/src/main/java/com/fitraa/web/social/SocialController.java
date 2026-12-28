package com.fitraa.web.social;

import com.fitraa.application.social.SocialService;
import com.fitraa.application.social.SocialService.FriendProfileView;
import com.fitraa.application.social.SocialService.FriendRequestView;
import com.fitraa.application.social.SocialService.JointInviteView;
import com.fitraa.application.social.SocialService.ModerationTicketView;
import com.fitraa.application.social.SocialService.PostCommentView;
import com.fitraa.application.social.SocialService.SocialOverviewView;
import com.fitraa.application.social.SocialService.UserSearchResultView;
import com.fitraa.application.social.SocialService.WorkoutPostView;
import com.fitraa.infrastructure.config.OpenApiConfig;
import com.fitraa.infrastructure.security.AuthenticatedUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/social")
@SecurityRequirement(name = OpenApiConfig.BEARER_SCHEME_NAME)
@Tag(name = "Friends & Social", description = "Ecossistema de amigos, sequência em conjunto, treinar juntos, disputa de cargas e stories/feed")
public class SocialController {

    private final SocialService socialService;

    public SocialController(SocialService socialService) {
        this.socialService = socialService;
    }

    @GetMapping("/overview")
    @Operation(summary = "Carrega o painel completo de Amigos: conexões, convites, treinar juntos, stories, feed, ranking e duelos")
    public ResponseEntity<SocialOverviewView> getOverview(
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(socialService.getOverview(currentUser.userId()));
    }

    @GetMapping("/search")
    @Operation(summary = "Busca atletas cadastrados por nome ou código de amizade")
    public ResponseEntity<List<UserSearchResultView>> searchUsers(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @RequestParam("q") String query
    ) {
        return ResponseEntity.ok(socialService.searchUsers(currentUser.userId(), query));
    }

    @GetMapping("/friends/{friendUserId}/profile")
    @Operation(summary = "Carrega o perfil fitness de um amigo confirmado (sem dados privados/e-mail)")
    public ResponseEntity<FriendProfileView> getFriendProfile(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @PathVariable UUID friendUserId
    ) {
        return ResponseEntity.ok(socialService.getFriendProfile(currentUser.userId(), friendUserId));
    }

    @PostMapping("/friends/request")
    @Operation(summary = "Envia um convite de amizade por ID de usuário ou código de amizade")
    public ResponseEntity<FriendRequestView> sendFriendRequest(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @Valid @RequestBody FriendRequestBody body
    ) {
        FriendRequestView view = socialService.sendFriendRequest(currentUser.userId(), body.targetUserId(), body.friendCode());
        return ResponseEntity.status(HttpStatus.CREATED).body(view);
    }

    @PostMapping("/friends/{friendshipId}/respond")
    @Operation(summary = "Aceita ou recusa um convite de amizade recebido")
    public ResponseEntity<Void> respondFriendRequest(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @PathVariable UUID friendshipId,
            @Valid @RequestBody RespondBody body
    ) {
        socialService.respondFriendRequest(currentUser.userId(), friendshipId, body.accept());
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/friends/{friendshipId}")
    @Operation(summary = "Remove uma amizade ou cancela um convite enviado")
    public ResponseEntity<Void> removeFriendship(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @PathVariable UUID friendshipId
    ) {
        socialService.removeFriendship(currentUser.userId(), friendshipId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/joint-workouts/invite")
    @Operation(summary = "Convida um amigo para treinar junto hoje (Meu treino, Treino do amigo ou Misto)")
    public ResponseEntity<JointInviteView> inviteJointWorkout(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @Valid @RequestBody JointWorkoutInviteBody body
    ) {
        JointInviteView view = socialService.inviteJointWorkout(
                currentUser.userId(),
                body.friendUserId(),
                body.mode(),
                body.note()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(view);
    }

    @PostMapping("/joint-workouts/{inviteId}/respond")
    @Operation(summary = "Confirma ou recusa um convite de treino juntos (ao confirmar, sincroniza o treino do dia)")
    public ResponseEntity<JointInviteView> respondJointWorkout(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @PathVariable UUID inviteId,
            @Valid @RequestBody RespondBody body
    ) {
        return ResponseEntity.ok(socialService.respondJointWorkout(currentUser.userId(), inviteId, body.accept()));
    }

    @PostMapping(value = "/posts", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Posta uma foto de comprovação do treino como Storie (24h) ou Feed visível apenas aos amigos")
    public ResponseEntity<WorkoutPostView> createPost(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "postType", defaultValue = "STORY") String postType,
            @RequestParam(value = "caption", required = false) String caption
    ) {
        WorkoutPostView created = socialService.createWorkoutPost(currentUser.userId(), file, postType, caption);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PostMapping("/posts/{postId}/react")
    @Operation(summary = "Adiciona, troca ou remove reação rápida em um storie ou post de treino")
    public ResponseEntity<WorkoutPostView> reactToPost(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @PathVariable UUID postId,
            @Valid @RequestBody ReactionBody body
    ) {
        return ResponseEntity.ok(socialService.toggleReaction(currentUser.userId(), postId, body.emoji()));
    }

    @DeleteMapping("/posts/{postId}")
    @Operation(summary = "Exclui uma foto ou storie publicado pelo próprio usuário")
    public ResponseEntity<Void> deletePost(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @PathVariable UUID postId
    ) {
        socialService.deletePost(currentUser.userId(), postId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/posts/{postId}/comments")
    @Operation(summary = "Lista comentários de um story ou post do feed")
    public ResponseEntity<List<PostCommentView>> listComments(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @PathVariable UUID postId
    ) {
        return ResponseEntity.ok(socialService.listComments(currentUser.userId(), postId));
    }

    @PostMapping("/posts/{postId}/comments")
    @Operation(summary = "Adiciona comentário em um story ou post do feed (com filtro de texto)")
    public ResponseEntity<PostCommentView> addComment(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @PathVariable UUID postId,
            @Valid @RequestBody CommentBody body
    ) {
        PostCommentView created = socialService.addComment(currentUser.userId(), postId, body.content());
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @DeleteMapping("/posts/{postId}/comments/{commentId}")
    @Operation(summary = "Remove um comentário próprio ou em sua publicação")
    public ResponseEntity<Void> deleteComment(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @PathVariable UUID postId,
            @PathVariable UUID commentId
    ) {
        socialService.deleteComment(currentUser.userId(), postId, commentId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/posts/{postId}/report")
    @Operation(summary = "Envia denúncia via ticket para o suporte com cópia da imagem, legenda e relato")
    public ResponseEntity<ModerationTicketView> reportPost(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            @PathVariable UUID postId,
            @Valid @RequestBody ReportPostBody body
    ) {
        ModerationTicketView ticket = socialService.reportPost(
                currentUser.userId(),
                postId,
                body.reasonCategory(),
                body.ticketContent(),
                body.hideForReporter()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(ticket);
    }

    public record FriendRequestBody(
            UUID targetUserId,
            @Size(max = 24) String friendCode
    ) {
    }

    public record RespondBody(boolean accept) {
    }

    public record JointWorkoutInviteBody(
            @NotNull UUID friendUserId,
            @NotBlank @Size(max = 24) String mode,
            @Size(max = 400) String note
    ) {
    }

    public record ReactionBody(
            @NotBlank @Size(max = 16) String emoji
    ) {
    }

    public record CommentBody(
            @NotBlank @Size(max = 320) String content
    ) {
    }

    public record ReportPostBody(
            @NotBlank @Size(max = 40) String reasonCategory,
            @NotBlank @Size(min = 8, max = 1000) String ticketContent,
            Boolean hideForReporter
    ) {
    }
}
