package com.rag.edu.knowledge.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.rag.edu.common.BizException;
import com.rag.edu.common.Result;
import com.rag.edu.common.UserContext;
import com.rag.edu.knowledge.dto.AssistantDtos.AssistantVO;
import com.rag.edu.knowledge.dto.ChatDtos.AskReq;
import com.rag.edu.knowledge.dto.ChatDtos.AskResp;
import com.rag.edu.knowledge.entity.QaRecord;
import com.rag.edu.knowledge.mapper.QaRecordMapper;
import com.rag.edu.knowledge.service.AssistantService;
import com.rag.edu.course.service.CourseAccessService;
import com.rag.edu.knowledge.service.rag.ChatService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Flux;

import java.util.List;

/**
 * 智能问答接口:提问 / 会话列表 / 历史记录 / 收藏
 */
@RestController
@RequestMapping("/api/chat")
@RequiredArgsConstructor
public class ChatController {

    private final ChatService chatService;
    private final QaRecordMapper qaRecordMapper;
    private final AssistantService assistantService;
    private final CourseAccessService courseAccessService;

    /** 提问(RAG 检索 + 大模型生成;可选指定助手,限定其绑定课程) */
    @PostMapping("/ask")
    public Result<AskResp> ask(@Valid @RequestBody AskReq req) {
        Long userId = UserContext.userId();
        AssistantVO assistant = req.assistantId() == null ? null : assistantService.getDetail(req.assistantId(), userId);
        List<Long> courseIds = resolveCourseIds(req.courseId(), userId, assistant);
        return Result.ok(chatService.ask(userId, req.sessionId(), req.question(), courseIds, assistant));
    }

    /** 流式提问(SSE):先推引用来源,再逐段推送回答,结束时落库并回传记录ID */
    @PostMapping(value = "/ask/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<String> askStream(@Valid @RequestBody AskReq req) {
        Long userId = UserContext.userId();
        AssistantVO assistant = req.assistantId() == null ? null : assistantService.getDetail(req.assistantId(), userId);
        List<Long> courseIds = resolveCourseIds(req.courseId(), userId, assistant);
        return chatService.askStream(userId, req.sessionId(), req.question(), courseIds, assistant);
    }

    private List<Long> resolveCourseIds(Long courseId, Long userId, AssistantVO assistant) {
        if (courseId != null) {
            courseAccessService.requireManagedCourse(courseId, userId);
            if (assistant != null && (assistant.courseIds() == null || !assistant.courseIds().contains(courseId))) {
                throw new BizException(403, "该课程不在助手绑定范围内");
            }
            return List.of(courseId);
        }
        if (assistant == null) return courseAccessService.listManagedCourseIds(userId);
        return assistant.courseIds() == null ? List.of() : assistant.courseIds();
    }

    /** 当前用户的会话列表 */
    @GetMapping("/sessions")
    public Result<List> sessions() {
        return Result.ok(qaRecordMapper.listSessions(UserContext.userId()));
    }

    /** 当前用户的全部问答记录(学习历史,最新在前) */
    @GetMapping("/records")
    public Result<List<QaRecord>> records() {
        return Result.ok(qaRecordMapper.selectList(new LambdaQueryWrapper<QaRecord>()
                .eq(QaRecord::getUserId, UserContext.userId())
                .orderByDesc(QaRecord::getCreateTime)
                .last("LIMIT 200")));
    }

    /** 某会话的问答记录 */
    @GetMapping("/history")
    public Result<List<QaRecord>> history(@RequestParam String sessionId) {
        return Result.ok(qaRecordMapper.selectList(new LambdaQueryWrapper<QaRecord>()
                .eq(QaRecord::getUserId, UserContext.userId())
                .eq(QaRecord::getSessionId, sessionId)
                .orderByAsc(QaRecord::getCreateTime)));
    }

    /** 收藏列表 */
    @GetMapping("/favorites")
    public Result<List<QaRecord>> favorites() {
        return Result.ok(qaRecordMapper.selectList(new LambdaQueryWrapper<QaRecord>()
                .eq(QaRecord::getUserId, UserContext.userId())
                .eq(QaRecord::getIsFavorite, 1)
                .orderByDesc(QaRecord::getCreateTime)));
    }

    /** 切换收藏状态 */
    @PostMapping("/{recordId}/favorite")
    public Result<Boolean> toggleFavorite(@PathVariable Long recordId) {
        QaRecord record = qaRecordMapper.selectById(recordId);
        if (record == null || !record.getUserId().equals(UserContext.userId())) {
            return Result.error(404, "记录不存在");
        }
        int next = record.getIsFavorite() != null && record.getIsFavorite() == 1 ? 0 : 1;
        record.setIsFavorite(next);
        qaRecordMapper.updateById(record);
        return Result.ok(next == 1);
    }
}
