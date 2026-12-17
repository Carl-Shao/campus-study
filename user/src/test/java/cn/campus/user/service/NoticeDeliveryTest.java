package cn.campus.user.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import cn.campus.core.client.NoticeClient;
import cn.campus.core.common.dto.Notice;
import cn.campus.user.dao.AccountDao;
import java.util.List;
import org.junit.jupiter.api.Test;

public class NoticeDeliveryTest {

    @Test
    public void flushDeliversAndDeletesTest() {
        AccountDao dao = mock(AccountDao.class);
        NoticeClient client = mock(NoticeClient.class);
        Notice notice = new Notice("event-1", 1L, "BLACKLIST", "账号已列入黑名单");
        when(dao.pending()).thenReturn(List.of(notice));

        new NoticeDelivery(dao, client).flush();

        verify(client).send(notice);
        verify(dao).delivered("event-1");
    }

    @Test
    public void flushWithoutPendingDoesNothingTest() {
        AccountDao dao = mock(AccountDao.class);
        NoticeClient client = mock(NoticeClient.class);
        when(dao.pending()).thenReturn(List.of());

        new NoticeDelivery(dao, client).flush();

        verifyNoInteractions(client);
        verify(dao, never()).delivered(anyString());
    }
}
