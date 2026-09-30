package com.smartpark.domain.auth.service;

import com.smartpark.domain.auth.entity.User;
import com.smartpark.domain.auth.repository.UserRepository;
import com.smartpark.domain.notification.email.EmailNotificationService;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.mockito.Mockito.*;

class PasswordChangedEmailListenerTest {
    @Test
    void committedResetEventQueuesExactlyOneNotice() {
        UserRepository users = mock(UserRepository.class);
        EmailNotificationService emails = mock(EmailNotificationService.class);
        User user = User.builder().id(7L).email("person@example.com").status(User.UserStatus.ACTIVE).build();
        when(users.findById(7L)).thenReturn(Optional.of(user));

        new PasswordChangedEmailListener(users, emails)
                .enqueueAfterCommit(new PasswordChangedEvent(7L, 88L));

        verify(emails).enqueuePasswordChanged(user, 88L);
    }

    @Test
    void queueFailureDoesNotEscapeAfterCommitListener() {
        UserRepository users = mock(UserRepository.class);
        EmailNotificationService emails = mock(EmailNotificationService.class);
        User user = User.builder().id(7L).email("person@example.com").status(User.UserStatus.ACTIVE).build();
        when(users.findById(7L)).thenReturn(Optional.of(user));
        doThrow(new IllegalStateException("queue unavailable"))
                .when(emails).enqueuePasswordChanged(user, 88L);

        new PasswordChangedEmailListener(users, emails)
                .enqueueAfterCommit(new PasswordChangedEvent(7L, 88L));

        verify(emails).enqueuePasswordChanged(user, 88L);
    }
}
