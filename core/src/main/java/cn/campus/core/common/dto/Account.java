package cn.campus.core.common.dto;

/**
 * 账号信息
 * @author Qi Shao
 * @date created in 2026/12/14
 */
public record Account(
        long id,
        String username,
        Role role,
        int credit,
        boolean blocked,
        int consecutiveNoShows) {}
