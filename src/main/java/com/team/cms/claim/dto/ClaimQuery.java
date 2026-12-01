package com.team.cms.claim.dto;

import com.team.cms.common.api.PageQuery;
import java.time.LocalDateTime;
import javax.validation.constraints.AssertTrue;
import javax.validation.constraints.Pattern;
import javax.validation.constraints.Positive;
import javax.validation.constraints.Size;
import org.springframework.format.annotation.DateTimeFormat;

/** 认领列表筛选；关键字、时间范围与排序均走白名单/参数化查询。 */
public class ClaimQuery extends PageQuery {
    @Pattern(regexp = "^(PENDING|APPROVED|REJECTED|CANCELLED|COMPLETED)?$",
        message = "认领状态不合法")
    private String status;

    @Positive(message = "物品ID必须为正整数")
    private Long itemId;

    @Size(max = 100, message = "关键字过长")
    private String keyword;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
    private LocalDateTime from;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
    private LocalDateTime to;

    @Pattern(regexp = "^(CREATED_ASC|CREATED_DESC)$", message = "排序方式不合法")
    private String sort = "CREATED_DESC";

    @AssertTrue(message = "开始时间不能晚于结束时间")
    public boolean isTimeRangeValid() {
        return from == null || to == null || !from.isAfter(to);
    }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Long getItemId() { return itemId; }
    public void setItemId(Long itemId) { this.itemId = itemId; }
    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }
    public LocalDateTime getFrom() { return from; }
    public void setFrom(LocalDateTime from) { this.from = from; }
    public LocalDateTime getTo() { return to; }
    public void setTo(LocalDateTime to) { this.to = to; }
    public String getSort() { return sort; }
    public void setSort(String sort) { this.sort = sort; }
}
