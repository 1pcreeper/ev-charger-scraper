package project.domain.model.dto.response;

import lombok.Builder;
import lombok.Data;
import project.domain.model.entity.enums.UserRole;

import java.util.Set;

@Data
@Builder
public class UserPrincipalResponseDTO {
    private UserResponseDTO user;
    private Set<UserRole> roles;
}
