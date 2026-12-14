package cn.campus.core.common.dto;

public record Notice(String eventKey, long userId, String kind, String message) {}
