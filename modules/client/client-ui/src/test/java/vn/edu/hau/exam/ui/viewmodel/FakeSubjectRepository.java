package vn.edu.hau.exam.ui.viewmodel;

import vn.edu.hau.exam.client.repository.SubjectItem;
import vn.edu.hau.exam.client.repository.SubjectRepository;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * In-memory fake implementation of {@link SubjectRepository} for unit tests.
 */
public class FakeSubjectRepository implements SubjectRepository {

    public final List<SubjectItem> items = new ArrayList<>();

    public FakeSubjectRepository() {
        items.add(new SubjectItem("LTM", "Lập trình mạng", "Mạng máy tính"));
        items.add(new SubjectItem("CSDL", "Cơ sở dữ liệu", "SQL và CSDL"));
    }

    @Override
    public List<SubjectItem> findAll() {
        return new ArrayList<>(items);
    }

    @Override
    public List<String> getSubjectNames() {
        List<String> names = new ArrayList<>(items.size());
        for (SubjectItem item : items) {
            names.add(item.getName());
        }
        return names;
    }

    @Override
    public boolean add(String code, String name, String description) {
        if (code == null || code.trim().isEmpty() || name == null || name.trim().isEmpty()) {
            return false;
        }
        String cleanCode = code.trim().toUpperCase();
        String cleanName = name.trim();
        for (SubjectItem item : items) {
            if (cleanCode.equalsIgnoreCase(item.getCode()) || cleanName.equalsIgnoreCase(item.getName())) {
                return false;
            }
        }
        items.add(new SubjectItem(cleanCode, cleanName, description != null ? description.trim() : ""));
        return true;
    }

    @Override
    public boolean delete(String code) {
        return items.removeIf(item -> item.getCode().equalsIgnoreCase(code));
    }

    @Override
    public boolean mergeFromQuestionSubjects(Collection<String> foundSubjects) {
        if (foundSubjects == null || foundSubjects.isEmpty()) {
            return false;
        }
        boolean changed = false;
        for (String name : foundSubjects) {
            if (name == null || name.trim().isEmpty()) {
                continue;
            }
            String trimmed = name.trim();
            boolean exists = items.stream().anyMatch(s -> s.getName().equalsIgnoreCase(trimmed));
            if (!exists) {
                items.add(new SubjectItem("SUBJ_" + (items.size() + 1), trimmed, "Tự động thêm"));
                changed = true;
            }
        }
        return changed;
    }
}
