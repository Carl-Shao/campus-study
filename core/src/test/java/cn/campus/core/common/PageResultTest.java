package cn.campus.core.common;

import static org.junit.jupiter.api.Assertions.*;

import cn.campus.core.exception.BusinessException;
import cn.campus.core.exception.Reason;
import java.util.List;
import org.junit.jupiter.api.Test;

public class PageResultTest {

    @Test
    public void ofTest() {
        List<Integer> all = List.of(1, 2, 3, 4, 5);
        PageResult<Integer> page = PageResult.of(all, 2, 2);
        assertEquals(5, page.total());
        assertEquals(2, page.page());
        assertEquals(2, page.size());
        assertEquals(List.of(3, 4), page.items());
    }

    @Test
    public void ofLastAndOutOfRangePageTest() {
        List<Integer> all = List.of(1, 2, 3);
        assertEquals(List.of(3), PageResult.of(all, 2, 2).items());
        assertTrue(PageResult.of(all, 10, 2).items().isEmpty());
    }

    @Test
    public void offsetTest() {
        assertEquals(0L, PageResult.offset(1, 10));
        assertEquals(20L, PageResult.offset(3, 10));
        assertEquals(200L, PageResult.offset(2, 200));
    }

    @Test
    public void offsetInvalidTest() {
        BusinessException ex = assertThrows(BusinessException.class, () -> PageResult.offset(0, 10));
        assertEquals(Reason.INVALID_PARAMETER, ex.reason);
        ex = assertThrows(BusinessException.class, () -> PageResult.offset(1, 0));
        assertEquals(Reason.INVALID_PARAMETER, ex.reason);
        ex = assertThrows(BusinessException.class, () -> PageResult.offset(1, 201));
        assertEquals(Reason.INVALID_PARAMETER, ex.reason);
    }
}
