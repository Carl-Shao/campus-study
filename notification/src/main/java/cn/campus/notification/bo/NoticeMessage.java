package cn.campus.notification.bo;

import cn.campus.core.common.dto.Notice;
import cn.campus.core.exception.BusinessException;
import cn.campus.core.exception.Reason;

/** 站内通知领域对象，维护通知内容的不变量并负责对外视图转换。 */
public record NoticeMessage(String eventKey, long userId, String kind, String message) {
    public NoticeMessage {
        if (eventKey == null || eventKey.isBlank() || eventKey.length() > 128)
            throw new BusinessException(Reason.INVALID_PARAMETER, "事件编号不能为空且不超过 128 字符");
        if (userId <= 0) throw new BusinessException(Reason.INVALID_PARAMETER, "接收用户无效");
        if (kind == null || kind.isBlank() || kind.length() > 32)
            throw new BusinessException(Reason.INVALID_PARAMETER, "通知类型不能为空且不超过 32 字符");
        if (message == null || message.isBlank() || message.length() > 500)
            throw new BusinessException(Reason.INVALID_PARAMETER, "通知内容不能为空且不超过 500 字符");
    }

    public static NoticeMessage from(Notice notice) {
        if (notice == null) throw new BusinessException(Reason.INVALID_PARAMETER, "通知不能为空");
        return new NoticeMessage(
                notice.eventKey(), notice.userId(), notice.kind(), notice.message());
    }

    public boolean sameEventAs(NoticeMessage other) {
        return other != null && eventKey.equals(other.eventKey);
    }

    public Notice view() {
        return new Notice(eventKey, userId, kind, message);
    }
}
