package cn.campus.notification.service;

import static org.springframework.http.HttpStatus.*;

import cn.campus.core.common.dto.*;
import cn.campus.notification.bo.*;
import cn.campus.notification.dao.*;
import java.util.*;
import org.springframework.stereotype.*;
import org.springframework.web.bind.annotation.*;

@Service
public record NoticeService(NoticeDao dao) {
    public void deliver(Notice n) {
        dao.saveOnce(n);
    }

    public List<Notice> forStudent(long id) {
        return dao.inbox(new Inbox(id));
    }
}
