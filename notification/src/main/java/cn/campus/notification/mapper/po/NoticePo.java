package cn.campus.notification.mapper.po;

import cn.campus.core.common.dto.Notice;

public record NoticePo(String eventKey, long userId, String kind, String message) {
    public Notice view() {
        return new Notice(eventKey, userId, kind, message);
    }
}
