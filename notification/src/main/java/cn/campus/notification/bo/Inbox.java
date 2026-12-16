package cn.campus.notification.bo;

import cn.campus.core.exception.BusinessException;
import cn.campus.core.exception.Reason;

/** 学生站内信收件箱查询条件。 */
public record Inbox(long owner) {
    public Inbox {
        if (owner <= 0) throw new BusinessException(Reason.INVALID_PARAMETER, "用户无效");
    }

    public boolean contains(NoticeMessage notice) {
        return notice != null && notice.userId() == owner;
    }
}
