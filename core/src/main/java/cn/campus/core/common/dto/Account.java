package cn.campus.core.common.dto;

public record Account(long id, String username, Role role, int credit, boolean blocked) {}
