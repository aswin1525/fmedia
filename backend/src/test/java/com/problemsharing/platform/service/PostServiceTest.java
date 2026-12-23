package com.problemsharing.platform.service;

import com.problemsharing.platform.exception.ApiException;
import com.problemsharing.platform.model.Comment;
import com.problemsharing.platform.model.Interaction;
import com.problemsharing.platform.model.Interaction.InteractionType;
import com.problemsharing.platform.model.ProblemPost;
import com.problemsharing.platform.repository.CommentRepository;
import com.problemsharing.platform.repository.InteractionRepository;
import com.problemsharing.platform.repository.ProblemPostRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PostServiceTest {

    @Mock
    private ProblemPostRepository postRepository;
    @Mock
    private CommentRepository commentRepository;
    @Mock
    private InteractionRepository interactionRepository;
    @InjectMocks
    private PostService postService;

    @Test
    void createPostIgnoresTheIdOwnerAndCountsSentByTheClient() {
        ProblemPost sent = post(99L, "someone-else");
        sent.setUpvotes(1000);
        sent.setReposts(1000);
        when(postRepository.save(sent)).thenReturn(sent);

        ProblemPost saved = postService.createPost(sent, "aswin");

        assertThat(saved.getId()).isNull();
        assertThat(saved.getUserAlias()).isEqualTo("aswin");
        assertThat(saved.getUpvotes()).isZero();
        assertThat(saved.getReposts()).isZero();
    }

    @Test
    void theFirstUpvoteIsSavedAndCounted() {
        ProblemPost post = post(1L, "owner");
        when(postRepository.findById(1L)).thenReturn(Optional.of(post));
        when(interactionRepository.findByPostIdAndUserAliasAndType(1L, "aswin", InteractionType.UPVOTE))
                .thenReturn(Optional.empty());

        postService.interact(1L, "aswin", InteractionType.UPVOTE);

        assertThat(post.getUpvotes()).isEqualTo(1);
        assertThat(post.getReposts()).isZero();
        verify(interactionRepository).save(any(Interaction.class));
    }

    @Test
    void aSecondUpvoteRemovesTheFirst() {
        ProblemPost post = post(1L, "owner");
        post.setUpvotes(1);
        Interaction existing = new Interaction();
        when(postRepository.findById(1L)).thenReturn(Optional.of(post));
        when(interactionRepository.findByPostIdAndUserAliasAndType(1L, "aswin", InteractionType.UPVOTE))
                .thenReturn(Optional.of(existing));

        postService.interact(1L, "aswin", InteractionType.UPVOTE);

        assertThat(post.getUpvotes()).isZero();
        verify(interactionRepository).delete(existing);
    }

    @Test
    void theOwnerCanDeleteAPostWithItsCommentsAndInteractions() {
        ProblemPost post = post(1L, "aswin");
        List<Comment> comments = List.of(new Comment());
        when(postRepository.findById(1L)).thenReturn(Optional.of(post));
        when(commentRepository.findByPostIdOrderByCreatedAtAsc(1L)).thenReturn(comments);

        postService.deletePost(1L, "aswin");

        verify(commentRepository).deleteAll(comments);
        verify(interactionRepository).deleteByPostId(1L);
        verify(postRepository).delete(post);
    }

    @Test
    void nobodyElseCanDeleteAPost() {
        when(postRepository.findById(1L)).thenReturn(Optional.of(post(1L, "owner")));

        assertThatThrownBy(() -> postService.deletePost(1L, "attacker"))
                .isInstanceOfSatisfying(ApiException.class,
                        error -> assertThat(error.getStatus()).isEqualTo(HttpStatus.FORBIDDEN));
        verify(postRepository, never()).delete(any(ProblemPost.class));
    }

    @Test
    void aMissingPostGivesNotFound() {
        when(postRepository.findById(5L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> postService.addComment(5L, "aswin", "hello", null))
                .isInstanceOfSatisfying(ApiException.class,
                        error -> assertThat(error.getStatus()).isEqualTo(HttpStatus.NOT_FOUND));
    }

    private static ProblemPost post(Long id, String owner) {
        ProblemPost post = new ProblemPost();
        post.setId(id);
        post.setUserAlias(owner);
        return post;
    }
}
