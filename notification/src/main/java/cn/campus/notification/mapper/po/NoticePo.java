package cn.campus.notification.mapper.po;

import cn.campus.notification.bo.NoticeMessage;

public record NoticePo(String eventKey, long userId, String kind, String message) {
    public NoticeMessage domain() {
        return new NoticeMessage(eventKey, userId, kind, message);
    }
}
