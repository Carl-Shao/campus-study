package cn.campus.reservation.controller.vo;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record BookingConfigVo(
        @NotNull(message = "签到宽限时间不能为空")
                @Min(value = 1, message = "签到宽限时间不能小于 1 秒")
                @Max(value = 3600, message = "签到宽限时间不能大于 3600 秒")
                Integer graceSeconds) {}
