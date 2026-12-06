package project.domain.service.manager;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import project.domain.model.entity.FileAsset;
import project.domain.repository.FileAssetRepository;
import project.domain.service.base.AbstractBaseService;

import java.util.Optional;

@Service
public class FileAssetManagerService extends AbstractBaseService<FileAsset, Long> {
    private final FileAssetRepository fileAssetRepository;

    @Autowired
    public FileAssetManagerService(FileAssetRepository fileAssetRepository) {
        super(fileAssetRepository, "FileAsset");
        this.fileAssetRepository = fileAssetRepository;
    }

    public Optional<FileAsset> findForUpdateById(Long id) {
        return fileAssetRepository.findForUpdateById(id);
    }
}
