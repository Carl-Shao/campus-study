package cn.campus.core.common.dto;

public record Account(long id, String username, String role, int credit, boolean blocked) {}
