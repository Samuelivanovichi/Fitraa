package com.fitraa.application.user;

import com.fitraa.application.exercise.port.MediaStoragePort;
import com.fitraa.domain.exception.ResourceNotFoundException;
import com.fitraa.domain.model.User;
import com.fitraa.domain.repository.UserRepository;
import com.fitraa.domain.security.OwnershipGuard;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class GetUserProfileUseCase {

    private final UserRepository userRepository;
    private final MediaStoragePort mediaStoragePort;

    public GetUserProfileUseCase(UserRepository userRepository, MediaStoragePort mediaStoragePort) {
        this.userRepository = userRepository;
        this.mediaStoragePort = mediaStoragePort;
    }

    @Transactional(readOnly = true)
    public UserProfileResult execute(UUID authenticatedUserId) {
        User user = userRepository.findById(authenticatedUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Usuário não encontrado."));
        OwnershipGuard.assertOwnedBy(user.getId(), authenticatedUserId);
        return UserProfileResult.from(user, mediaStoragePort.resolveUrl(user.getAvatarObjectKey()));
    }
}
