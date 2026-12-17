package cn.campus.core.common;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

public class ResultTest {

    @Test
    public void okTest() {
        Result<String> result = Result.ok("data");
        assertEquals(0, result.errno());
        assertEquals("成功", result.errmsg());
        assertEquals("data", result.data());
    }

    @Test
    public void failTest() {
        Result<Void> result = Result.fail(40001, "请重新登录");
        assertEquals(40001, result.errno());
        assertEquals("请重新登录", result.errmsg());
        assertNull(result.data());
    }
}
