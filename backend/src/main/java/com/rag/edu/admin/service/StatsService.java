package com.rag.edu.admin.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.rag.edu.knowledge.entity.DocChunk;
import com.rag.edu.knowledge.entity.DocResource;
import com.rag.edu.knowledge.entity.QaRecord;
import com.rag.edu.system.entity.SysUser;
import com.rag.edu.knowledge.mapper.DocChunkMapper;
import com.rag.edu.knowledge.mapper.DocResourceMapper;
import com.rag.edu.knowledge.mapper.QaRecordMapper;
import com.rag.edu.system.mapper.QuotaLogMapper;
import com.rag.edu.system.mapper.SysUserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 系统运行统计(管理员看板)
 */
@Service
@RequiredArgsConstructor
public class StatsService {

    private final SysUserMapper userMapper;
    private final DocResourceMapper resourceMapper;
    private final DocChunkMapper chunkMapper;
    private final QaRecordMapper qaRecordMapper;
    private final QuotaLogMapper quotaLogMapper;

    public Map<String, Object> overview() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("userCount", userMapper.selectCount(null));
        data.put("docCount", resourceMapper.selectCount(null));
        data.put("chunkCount", chunkMapper.selectCount(null));
        data.put("qaCount", qaRecordMapper.selectCount(null));
        data.put("parsedCount", resourceMapper.selectCount(
                new LambdaQueryWrapper<DocResource>()
                        .eq(DocResource::getParseStatus, 1)));
        return data;
    }

    public List<Map<String, Object>> qaTrend(int days) {
        return qaRecordMapper.countDaily(LocalDateTime.now().minusDays(days));
    }

    public List<Map<String, Object>> docsByCourse() {
        return resourceMapper.countByCourse();
    }

    /** 问答日志(分页) */
    public Map<String, Object> qaLogs(long page, long size) {
        Page<QaRecord> result = qaRecordMapper.selectPage(
                new Page<>(page, size),
                new LambdaQueryWrapper<QaRecord>()
                        .orderByDesc(QaRecord::getCreateTime));
        result.getRecords().forEach(r -> {
            r.setAnswer(abbreviate(r.getAnswer(), 80));
            r.setReference(abbreviate(r.getReference(), 120));
        });
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("total", result.getTotal());
        data.put("records", result.getRecords());
        return data;
    }

    /** AI 用量看板:当月各动作汇总 + 用量 Top 用户 + 最近记账明细 */
    public Map<String, Object> aiUsage() {
        String month = YearMonth.now().format(DateTimeFormatter.ofPattern("yyyyMM"));
        List<Map<String, Object>> topUsers = quotaLogMapper.topUsersByMonth(month);
        for (Map<String, Object> row : topUsers) {
            SysUser u = userMapper.selectById(Long.valueOf(row.get("userId").toString()));
            if (u != null) {
                row.put("username", u.getNickname() == null || u.getNickname().isBlank()
                        ? u.getUsername() : u.getNickname());
            }
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("month", month);
        data.put("byAction", quotaLogMapper.sumByMonth(month));
        data.put("topUsers", topUsers);
        data.put("recent", quotaLogMapper.recent(50));
        return data;
    }

    private String abbreviate(String s, int max) {
        if (s == null) {
            return null;
        }
        return s.length() <= max ? s : s.substring(0, max) + "...";
    }
}
