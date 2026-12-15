package cn.campus.user.controller.vo;

public record CredentialsVo(
    @jakarta.validation.constraints.NotBlank String username,
    @jakarta.validation.constraints.NotBlank String password) {}
