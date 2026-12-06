package project.domain.model.bo;

import project.domain.model.entity.enums.FileMediaKind;

public record FileInspectionBO(FileMediaKind mediaKind, String mimeType) {
}
