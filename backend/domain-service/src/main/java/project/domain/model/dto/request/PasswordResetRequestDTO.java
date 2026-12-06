package project.domain.model.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class PasswordResetRequestDTO {
    @NotBlank
    private String token;

    @NotBlank
    private String newPassword;
}
