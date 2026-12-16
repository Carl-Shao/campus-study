package cn.campus.core.common.dto;

/**
 * 登录身份
 * @author Qi Shao
 * @date created in 2026/12/14
 * JWT 解析和 @LoginUser 参数
 */
public record Identity(long id, Role role) {}
