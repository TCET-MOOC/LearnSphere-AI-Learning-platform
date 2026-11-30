package com.MOOC.OnlineLearningPlatfrom.Repository;

import com.MOOC.OnlineLearningPlatfrom.Entity.Question;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface QuestionRepository extends JpaRepository<Question, Long> {

    /** H-03: question counts for several tests in one statement. Rows are {testId, count}. */
    @org.springframework.data.jpa.repository.Query("select q.test.testId, count(q) from Question q where q.test.testId in :testIds group by q.test.testId")
    java.util.List<Object[]> countByTestIds(@org.springframework.data.repository.query.Param("testIds") java.util.Collection<Long> testIds);
    List<Question> findByTest_TestId(Long testId);
    /** All questions of several tests in one query (W7-16 teacher assessments counts). */
    List<Question> findByTest_TestIdIn(java.util.Collection<Long> testIds);
}