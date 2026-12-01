package vn.edu.hau.exam.client.repository;

import java.util.Collection;
import java.util.List;

/**
 * Repository abstraction for managing local exam subject catalog entries.
 */
public interface SubjectRepository {

    List<SubjectItem> findAll();

    List<String> getSubjectNames();

    boolean add(String code, String name, String description);

    boolean delete(String code);

    /**
     * Merges subject names discovered from server question bank into local catalog.
     *
     * @return {@code true} if at least one new subject was added.
     */
    boolean mergeFromQuestionSubjects(Collection<String> foundSubjects);
}
