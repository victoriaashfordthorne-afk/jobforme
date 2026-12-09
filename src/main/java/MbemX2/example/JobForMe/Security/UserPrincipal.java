package MbemX2.example.JobForMe.Security;




import MbemX2.example.JobForMe.Entity.User;
import MbemX2.example.JobForMe.enums.AccountStatus;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

@Getter
@RequiredArgsConstructor
public class UserPrincipal implements UserDetails {

    private final Long userId;

    private final String phoneNumber;

    private final Collection<? extends GrantedAuthority> authorities;

    private final AccountStatus accountStatus;

    public static UserPrincipal create(User user) {

        Collection<GrantedAuthority> authorities = new ArrayList<>();

        user.getRoles().forEach(role ->
                authorities.add(
                        new SimpleGrantedAuthority("ROLE_" + role.name())
                )
        );

        return new UserPrincipal(
                user.getId(),
                user.getPhoneNumber(),
                authorities,
                user.getAccountStatus()
        );
    }

    /** The phone number, or "user-<id>" for a Google-only account without one (never null). */
    @Override
    public String getUsername() {
        return phoneNumber != null ? phoneNumber : "user-" + userId;
    }

    @Override
    public String getPassword() {
        return "";
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return accountStatus == AccountStatus.ACTIVE;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    public boolean isEnabled() {
        return accountStatus == AccountStatus.ACTIVE;
    }
}

