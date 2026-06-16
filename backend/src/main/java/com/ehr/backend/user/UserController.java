package com.ehr.backend.user;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserRepository userRepository;

    public UserController(
            UserRepository userRepository
    ) {
        this.userRepository = userRepository;
    }

    @GetMapping("/me")
    public UserProfileResponse getCurrentUser(
            Authentication authentication
    ) {
        User user = getAuthenticatedUser(
                authentication
        );

        return new UserProfileResponse(
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                user.getRole(),
                user.getWalletAddress()
        );
    }

    /*
     * Hastanın erişim verebileceği doktorları listeler.
     */
    @GetMapping("/doctors")
    @PreAuthorize("hasRole('PATIENT')")
    public List<DoctorListResponse> getDoctors() {
        return userRepository
                .findAllByRoleOrderByFullNameAsc(
                        Role.DOCTOR
                )
                .stream()
                .map(this::toDoctorListResponse)
                .toList();
    }

    private User getAuthenticatedUser(
            Authentication authentication
    ) {
        if (
                authentication == null
                        || authentication.getName() == null
                        || authentication.getName().isBlank()
        ) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Authenticated user could not be determined"
            );
        }

        return userRepository
                .findByEmailIgnoreCase(
                        authentication.getName()
                )
                .orElseThrow(
                        () -> new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "User not found"
                        )
                );
    }

    private DoctorListResponse toDoctorListResponse(
            User doctor
    ) {
        String walletAddress =
                doctor.getWalletAddress();

        boolean blockchainReady =
                walletAddress != null
                        && !walletAddress.isBlank();

        return new DoctorListResponse(
                doctor.getId(),
                doctor.getFullName(),
                doctor.getEmail(),
                walletAddress,
                blockchainReady
        );
    }
}