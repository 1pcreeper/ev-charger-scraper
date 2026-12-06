package project.domain.controller.common.admin;

import org.springframework.security.access.annotation.Secured;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import project.domain.model.dto.base.response.APIBaseResponseDTO;
import project.domain.model.dto.base.response.PaginationBaseResponseDTO;
import project.domain.model.dto.request.UserRequestDTO;
import project.domain.model.dto.response.UserResponseDTO;
import project.domain.service.common.UserService;

@RestController
@RequestMapping("/admin/users")
@Secured("ADMIN")
public class AdminUserController {
    private final UserService userService;

    @Autowired
    public AdminUserController(UserService userService) {
        this.userService = userService;
    }

    @PostMapping
    public ResponseEntity<APIBaseResponseDTO<UserResponseDTO>> createUser(
            @RequestBody @Valid UserRequestDTO requestDto
    ) {
        return ResponseEntity.ok(APIBaseResponseDTO.success(userService.createUser(requestDto)));
    }

    @PutMapping("/{id}")
    public ResponseEntity<APIBaseResponseDTO<UserResponseDTO>> updateUser(
            @PathVariable Long id,
            @RequestBody @Valid UserRequestDTO requestDto
    ) {
        return ResponseEntity.ok(APIBaseResponseDTO.success(userService.updateUser(id, requestDto)));
    }

    @GetMapping
    public ResponseEntity<APIBaseResponseDTO<PaginationBaseResponseDTO<UserResponseDTO>>> findAll(
            @PageableDefault Pageable pageable
    ) {
        return ResponseEntity.ok(APIBaseResponseDTO.success(userService.findAll(pageable)));
    }
}
