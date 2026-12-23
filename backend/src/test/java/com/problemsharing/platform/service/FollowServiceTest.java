package com.problemsharing.platform.service;

import com.problemsharing.platform.exception.ApiException;
import com.problemsharing.platform.model.Follow;
import com.problemsharing.platform.repository.FollowRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FollowServiceTest {

    @Mock
    private FollowRepository followRepository;
    @InjectMocks
    private FollowService followService;

    @Test
    void followingSomeoneNewSavesTheFollow() {
        when(followRepository.findByFollowerAliasAndFollowingAlias("aswin", "friend")).thenReturn(Optional.empty());

        assertThat(followService.toggleFollow("aswin", "friend")).isTrue();

        ArgumentCaptor<Follow> saved = ArgumentCaptor.forClass(Follow.class);
        verify(followRepository).save(saved.capture());
        assertThat(saved.getValue().getFollowerAlias()).isEqualTo("aswin");
        assertThat(saved.getValue().getFollowingAlias()).isEqualTo("friend");
    }

    @Test
    void followingAgainUnfollows() {
        Follow existing = new Follow();
        when(followRepository.findByFollowerAliasAndFollowingAlias("aswin", "friend")).thenReturn(Optional.of(existing));

        assertThat(followService.toggleFollow("aswin", "friend")).isFalse();
        verify(followRepository).delete(existing);
    }

    @Test
    void youCannotFollowYourself() {
        assertThatThrownBy(() -> followService.toggleFollow("aswin", "aswin"))
                .isInstanceOf(ApiException.class)
                .hasMessage("Cannot follow yourself");
        verifyNoInteractions(followRepository);
    }

    @Test
    void countsBothDirections() {
        when(followRepository.countByFollowerAlias("aswin")).thenReturn(3L);
        when(followRepository.countByFollowingAlias("aswin")).thenReturn(7L);

        assertThat(followService.getFollowCounts("aswin")).isEqualTo(Map.of("following", 3L, "followers", 7L));
    }
}
