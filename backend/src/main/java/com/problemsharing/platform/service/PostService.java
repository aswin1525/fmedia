package com.problemsharing.platform.service;

import com.problemsharing.platform.exception.ApiException;
import com.problemsharing.platform.model.Comment;
import com.problemsharing.platform.model.Interaction;
import com.problemsharing.platform.model.ProblemPost;
import com.problemsharing.platform.repository.CommentRepository;
import com.problemsharing.platform.repository.InteractionRepository;
import com.problemsharing.platform.repository.ProblemPostRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class PostService {
    private final ProblemPostRepository postRepository;
    private final CommentRepository commentRepository;
    private final InteractionRepository interactionRepository;

    public PostService(ProblemPostRepository postRepository, CommentRepository commentRepository,
            InteractionRepository interactionRepository) {
        this.postRepository = postRepository;
        this.commentRepository = commentRepository;
        this.interactionRepository = interactionRepository;
    }

    public ProblemPost createPost(ProblemPost post, String userAlias) {
        // Never trust these from the request: a sent id would overwrite someone else's post.
        post.setId(null);
        post.setUserAlias(userAlias);
        post.setUpvotes(0);
        post.setReposts(0);
        return postRepository.save(post);
    }

    public List<ProblemPost> getAllPosts() {
        return postRepository.findAllByOrderByCreatedAtDesc();
    }

    public ProblemPost getPostById(Long id) {
        return postRepository.findById(id).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Post not found"));
    }

    @Transactional
    public void interact(Long postId, String userAlias, Interaction.InteractionType type) {
        ProblemPost post = getPostById(postId);

        interactionRepository.findByPostIdAndUserAliasAndType(postId, userAlias, type)
            .ifPresentOrElse(
                // If interaction exists, remove it (toggle off)
                interaction -> {
                    interactionRepository.delete(interaction);
                    if (type == Interaction.InteractionType.UPVOTE) {
                        post.setUpvotes(Math.max(0, post.getUpvotes() - 1));
                    } else {
                        post.setReposts(Math.max(0, post.getReposts() - 1));
                    }
                },
                // If interaction doesn't exist, add it (toggle on)
                () -> {
                    Interaction interaction = new Interaction();
                    interaction.setPost(post);
                    interaction.setUserAlias(userAlias);
                    interaction.setType(type);
                    interactionRepository.save(interaction);

                    if (type == Interaction.InteractionType.UPVOTE) {
                        post.setUpvotes(post.getUpvotes() + 1);
                    } else {
                        post.setReposts(post.getReposts() + 1);
                    }
                }
            );

        postRepository.save(post);
    }

    @Transactional
    public void deletePost(Long postId, String userAlias) {
        ProblemPost post = getPostById(postId);
        if (!post.getUserAlias().equals(userAlias)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "You can only delete your own posts.");
        }
        
        List<Comment> comments = commentRepository.findByPostIdOrderByCreatedAtAsc(postId);
        commentRepository.deleteAll(comments);
        
        interactionRepository.deleteByPostId(postId);
        
        postRepository.delete(post);
    }

    public Comment addComment(Long postId, String userAlias, String content, Long parentId) {
        ProblemPost post = getPostById(postId);
        Comment comment = new Comment();
        comment.setPost(post);
        comment.setUserAlias(userAlias);
        comment.setContent(content);
        comment.setParentId(parentId);
        return commentRepository.save(comment);
    }

    public List<Comment> getComments(Long postId) {
        return commentRepository.findByPostIdOrderByCreatedAtAsc(postId);
    }
}
