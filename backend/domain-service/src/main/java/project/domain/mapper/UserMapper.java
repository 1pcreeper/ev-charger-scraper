package project.domain.mapper;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import project.domain.model.dto.objects.UserDTO;
import project.domain.model.dto.request.UserRequestDTO;
import project.domain.model.dto.response.UserResponseDTO;
import project.domain.model.entity.User;

@Component
public class UserMapper {
    private final PasswordEncoder passwordEncoder;

    @Autowired
    public UserMapper(PasswordEncoder passwordEncoder) {
        this.passwordEncoder = passwordEncoder;
    }

    public UserResponseDTO toUserResponseDTO(User entity) {
        return UserResponseDTO.builder()
                .id(entity.getId())
                .name(entity.getName())
                .build();
    }

    public User toUser(UserRequestDTO dto) {
        return toUserWithEncoded(new User(), dto);
    }

    public User toUserWithEncoded(User user, UserRequestDTO dto) {
        user.setPassword(passwordEncoder.encode(dto.getPassword()));
        user.setName(dto.getName());
        return user;
    }

    public UserDTO toUserDTO(User entity) {
        if (entity == null) {
            return null;
        }
        return UserDTO.builder()
                .id(entity.getId())
                .name(entity.getName())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }
}
