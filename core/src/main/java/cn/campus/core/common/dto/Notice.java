package cn.campus.core.common.dto;

/**
 * 通知事件
 * @author Qi Shao
 * @date created in 2026/12/14
 */
public record Notice(String eventKey, long userId, String kind, String message) {}
