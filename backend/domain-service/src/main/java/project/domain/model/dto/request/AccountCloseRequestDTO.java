package project.domain.model.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class AccountCloseRequestDTO {
    @NotBlank
    private String currentPassword;
}
