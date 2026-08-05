package com.anvorax.user.mapper;

import com.anvorax.user.dto.PublicUserResponse;
import com.anvorax.user.dto.UserResponse;
import com.anvorax.user.entity.User;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface UserMapper {

	UserResponse toUserResponse(User user);

	PublicUserResponse toPublicUserResponse(User user);
}
