
package MbemX2.example.JobForMe.Entity;

import MbemX2.example.JobForMe.enums.AccountStatus;
import MbemX2.example.JobForMe.enums.RoleName;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;

@Entity
@Table(
        name = "users",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_users_phone_number",
                        columnNames = "phone_number"
                ),
                @UniqueConstraint(
                        name = "uk_users_email",
                        columnNames = "email"
                )
        }
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Schema(description = "Represents a registered JobForMe user.")
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Schema(
            description = "Unique identifier of the user.",
            example = "1",
            accessMode = Schema.AccessMode.READ_ONLY
    )
    private Long id;

    @Column(name = "full_name", nullable = false, length = 100)
    @Schema(
            description = "Full name of the user.",
            example = "John Mbarga",
            requiredMode = Schema.RequiredMode.REQUIRED
    )
    private String fullName;

    /** Verified by SMS code at registration. Null for accounts created through Google sign-in. */
    @Column(name = "phone_number", length = 20)
    @Schema(
            description = "Unique phone number used for OTP verification; null for Google-only accounts.",
            example = "+237690123456"
    )
    private String phoneNumber;

    @Column(nullable = false, length = 150)
    @Schema(
            description = "Unique email address used for login and password recovery.",
            example = "john@example.com",
            requiredMode = Schema.RequiredMode.REQUIRED
    )
    private String email;

    @Getter(AccessLevel.NONE)
    @Column(name = "password_hash", length = 255)
    @Schema(
            description = "BCrypt-hashed account password. Never exposed in API responses.",
            accessMode = Schema.AccessMode.WRITE_ONLY
    )
    private String passwordHash;

    @Column(name = "google_subject", unique = true, length = 255)
    @Schema(description = "Unique Google account identifier.")
    private String googleSubject;

    @Column(name = "profile_photo", length = 1000)
    @Schema(
            description = "Cloudinary URL of the user's profile photo.",
            example = "https://res.cloudinary.com/demo/image/upload/profile.jpg"
    )
    private String profilePhoto;

    @Enumerated(EnumType.STRING)
    @Column(name = "account_status", nullable = false, length = 20)
    @Schema(
            description = "Current account status.",
            example = "ACTIVE",
            accessMode = Schema.AccessMode.READ_ONLY
    )
    private AccountStatus accountStatus = AccountStatus.ACTIVE;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(
            name = "user_roles",
            joinColumns = @JoinColumn(name = "user_id")
    )
    @Enumerated(EnumType.STRING)
    @Column(name = "role_name", nullable = false, length = 30)
    @Schema(
            description = "Roles assigned to the user.",
            example = "[\"CUSTOMER\", \"SERVICE_PROVIDER\"]"
    )
    private Set<RoleName> roles = new HashSet<>();

    @Column(name = "created_at", nullable = false, updatable = false)
    @Schema(
            description = "Date and time the account was created.",
            accessMode = Schema.AccessMode.READ_ONLY
    )
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    @Schema(
            description = "Date and time the account was last updated.",
            accessMode = Schema.AccessMode.READ_ONLY
    )
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }

    public static User createCustomer(
            String fullName,
            String phoneNumber,
            String email
    ) {
        User user = new User();

        user.fullName = fullName;
        user.phoneNumber = phoneNumber;
        user.email = email;

        user.roles.add(RoleName.CUSTOMER);

        return user;
    }

    public static User createAfterPhoneVerification(
            String fullName,
            String phoneNumber,
            String email
    ) {
        User user = new User();

        user.fullName = fullName;
        user.phoneNumber = phoneNumber;
        user.email = email;

        user.roles.add(RoleName.CUSTOMER);

        return user;
    }

    /**
     * An account created by Google sign-in: identified by its Google subject and Google-verified
     * email, without a phone number or password. Always a plain CUSTOMER: Google never grants
     * SERVICE_PROVIDER or ADMIN.
     */
    public static User createFromGoogle(
            String fullName,
            String email,
            String googleSubject,
            String profilePhoto
    ) {
        if (email == null || email.isBlank()) {
            throw new IllegalArgumentException("A verified Google email is required.");
        }

        User user = new User();

        user.fullName = fullName == null || fullName.isBlank() ? email.trim() : fullName.trim();
        user.email = email.trim();
        user.phoneNumber = null;
        user.profilePhoto = profilePhoto;
        user.linkGoogleAccount(googleSubject);

        user.roles.add(RoleName.CUSTOMER);

        return user;
    }

    public boolean hasPhoneNumber() {
        return phoneNumber != null && !phoneNumber.isBlank();
    }

    public void updatePasswordHash(String passwordHash) {
        if (passwordHash == null || passwordHash.isBlank()) {
            throw new IllegalArgumentException(
                    "Password hash cannot be empty."
            );
        }

        this.passwordHash = passwordHash;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public boolean hasPassword() {
        return passwordHash != null && !passwordHash.isBlank();
    }

    public void linkGoogleAccount(String googleSubject) {

        if (googleSubject == null || googleSubject.isBlank()) {
            throw new IllegalArgumentException(
                    "Google account identifier is required."
            );
        }

        if (this.googleSubject != null &&
                !this.googleSubject.equals(googleSubject)) {
            throw new IllegalStateException(
                    "This account is already linked to another Google account."
            );
        }

        this.googleSubject = googleSubject;
    }

    public void updateProfile(
            String fullName,
            String email,
            String profilePhoto
    ) {
        this.fullName = fullName;
        this.email = email;
        this.profilePhoto = profilePhoto;
    }

    public void changePhoneNumber(String newPhoneNumber) {

        if (newPhoneNumber == null || newPhoneNumber.isBlank()) {
            throw new IllegalArgumentException(
                    "Phone number is required."
            );
        }

        this.phoneNumber = newPhoneNumber.trim();
    }

    public void updateProfilePhoto(String profilePhoto) {
        this.profilePhoto = profilePhoto;
    }

    public void suspendAccount() {
        this.accountStatus = AccountStatus.SUSPENDED;
    }

    public void reactivateAccount() {
        this.accountStatus = AccountStatus.ACTIVE;
    }

    public void grantServiceProviderRole() {
        this.roles.add(RoleName.SERVICE_PROVIDER);
    }

    public void revokeServiceProviderRole() {
        this.roles.remove(RoleName.SERVICE_PROVIDER);
    }

    /** Used only by the start-up administrator bootstrap (see AdminBootstrapService). */
    public void grantAdministratorRole() {
        this.roles.add(RoleName.ADMIN);
    }

    public boolean isAdministrator() {
        return roles.contains(RoleName.ADMIN);
    }
}
