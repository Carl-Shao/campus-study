package cn.campus.core.common;

import cn.campus.core.exception.*;
import java.util.List;

/**
 * 分页结果
 * @author Qi Shao
 * @date created in 2026/12/14
 */
public record PageResult<T>(long total, int page, int size, List<T> items) {
    public static <T> PageResult<T> of(List<T> all, int page, int size) {
        int start = (int) Math.min(all.size(), offset(page, size));
        int end = (int) Math.min(all.size(), (long) start + size);
        return new PageResult<>(all.size(), page, size, List.copyOf(all.subList(start, end)));
    }

    public static long offset(int page, int size) {
        if (page < 1 || size < 1 || size > 200)
            throw new BusinessException(Reason.INVALID_PARAMETER, "page 从 1 开始，size 为 1～200");
        return (long) (page - 1) * size;
    }
}
