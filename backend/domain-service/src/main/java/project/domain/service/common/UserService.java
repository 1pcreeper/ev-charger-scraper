package project.domain.service.common;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import project.domain.mapper.PaginationMapper;
import project.domain.mapper.UserMapper;
import project.domain.model.dto.base.response.PaginationBaseResponseDTO;
import project.domain.model.dto.objects.UserDTO;
import project.domain.model.dto.request.UserRequestDTO;
import project.domain.model.dto.response.UserPrincipalResponseDTO;
import project.domain.model.dto.response.UserResponseDTO;
import project.domain.model.entity.User;
import project.domain.model.entity.enums.UserRole;
import project.domain.model.exception.ResourceNotFoundException;
import project.domain.service.checker.AccountCheckerService;
import project.domain.service.checker.UserCheckerService;
import project.domain.service.auth.PasswordAuthService;
import project.domain.service.manager.UserManagerService;

import java.util.Set;

@Service
public class UserService {
    private final UserManagerService userManagerService;
    private final UserCheckerService userCheckerService;
    private final AccountCheckerService accountCheckerService;
    private final PasswordAuthService passwordAuthService;
    private final UserMapper userMapper;
    private final PaginationMapper paginationMapper;

    @Autowired
    public UserService(
            UserManagerService userManagerService,
            UserCheckerService userCheckerService,
            AccountCheckerService accountCheckerService,
            PasswordAuthService passwordAuthService,
            UserMapper userMapper,
            PaginationMapper paginationMapper
    ) {
        this.userManagerService = userManagerService;
        this.userCheckerService = userCheckerService;
        this.accountCheckerService = accountCheckerService;
        this.passwordAuthService = passwordAuthService;
        this.userMapper = userMapper;
        this.paginationMapper = paginationMapper;
    }

    public PaginationBaseResponseDTO<UserResponseDTO> findByNameContaining(
            String partialName,
            Pageable pageable
    ) {
        return paginationMapper.toDTO(
                userManagerService.findByNameContaining(partialName, pageable),
                userMapper::toUserResponseDTO
        );
    }

    public PaginationBaseResponseDTO<UserResponseDTO> findAll(Pageable pageable) {
        return paginationMapper.toDTO(userManagerService.findAll(pageable), userMapper::toUserResponseDTO);
    }

    public UserPrincipalResponseDTO findMyself(User user) {
        return UserPrincipalResponseDTO.builder()
                .user(userMapper.toUserResponseDTO(user))
                .roles(user.getRoles())
                .build();
    }

    public UserDTO findByName(String name) {
        User existingUser = userManagerService.findByName(name)
                .orElseThrow(() -> new ResourceNotFoundException("User not found by name: " + name));
        return userMapper.toUserDTO(existingUser);
    }

    @Transactional
    public UserResponseDTO createUser(UserRequestDTO requestDto) {
        userCheckerService.checkNameAvailable(requestDto.getName(), null);
        accountCheckerService.checkNewPassword(requestDto.getPassword());
        User user = userMapper.toUser(requestDto);
        user.setActive(true);
        user.setRoles(Set.of(UserRole.USER));
        return userMapper.toUserResponseDTO(userManagerService.save(user));
    }

    @Transactional
    public UserResponseDTO updateUser(Long id, UserRequestDTO requestDto) {
        User user = userManagerService.findManagedById(id);
        userCheckerService.checkNameAvailable(requestDto.getName(), id);
        user.setName(requestDto.getName());
        userManagerService.save(user);
        passwordAuthService.replacePassword(id, requestDto.getPassword());
        return userMapper.toUserResponseDTO(user);
    }
}
