package project.domain.model.dto.request;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.ToString;
import org.springframework.web.multipart.MultipartFile;
import project.domain.model.entity.enums.FilePurpose;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FileUploadRequestDTO {
    @NotNull
    @ToString.Exclude
    private MultipartFile file;

    @NotNull
    private FilePurpose purpose;
}
