package com.bookmyevent.userservice.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UserRequest(@NotBlank String name ,@Email @NotBlank String email, @NotNull @Size(min=6) String password) {
	

}
