package com.rag.edu.course.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.rag.edu.common.BizException;
import com.rag.edu.course.entity.Chapter;
import com.rag.edu.course.entity.KnowledgePoint;
import com.rag.edu.course.mapper.ChapterMapper;
import com.rag.edu.course.mapper.KnowledgePointMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 章节(分类第三层)管理,归属校验到课程创建人.
 */
@Service
@RequiredArgsConstructor
public class ChapterService {

    private final ChapterMapper chapterMapper;
    private final CourseAccessService courseAccessService;
    private final KnowledgePointMapper knowledgePointMapper;

    public List<Chapter> listByCourse(Long courseId, Long userId) {
        courseAccessService.requireReadableCourse(courseId, userId);
        return chapterMapper.selectList(new LambdaQueryWrapper<Chapter>()
                .eq(Chapter::getCourseId, courseId)
                .orderByAsc(Chapter::getOrderNum));
    }

    public void save(Chapter chapter, Long userId) {
        courseAccessService.requireManagedCourse(chapter.getCourseId(), userId);
        if (chapter.getOrderNum() == null) {
            chapter.setOrderNum(0);
        }
        if (chapter.getChapterId() == null) {
            chapterMapper.insert(chapter);
        } else {
            Chapter db = chapterMapper.selectById(chapter.getChapterId());
            if (db == null || !db.getCourseId().equals(chapter.getCourseId())) {
                throw new BizException(403, "无权修改该章节");
            }
            chapterMapper.updateById(chapter);
        }
    }

    public void delete(Long chapterId, Long userId) {
        Chapter db = chapterMapper.selectById(chapterId);
        if (db == null) {
            return;
        }
        courseAccessService.requireManagedCourse(db.getCourseId(), userId);
        Long kps = knowledgePointMapper.selectCount(new LambdaQueryWrapper<KnowledgePoint>()
                .eq(KnowledgePoint::getChapterId, chapterId));
        Long children = chapterMapper.selectCount(new LambdaQueryWrapper<Chapter>()
                .eq(Chapter::getParentId, chapterId));
        if (kps > 0 || children > 0) {
            throw new BizException("该章节下还有知识点/子章节,请先删除");
        }
        chapterMapper.deleteById(chapterId);
    }

}
