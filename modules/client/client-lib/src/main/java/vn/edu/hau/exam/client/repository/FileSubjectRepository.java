package vn.edu.hau.exam.client.repository;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * File-backed {@link SubjectRepository} persisting subject definitions in JSON format.
 */
public class FileSubjectRepository implements SubjectRepository {

    private static final Logger log = LoggerFactory.getLogger(FileSubjectRepository.class);
    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final Path DEFAULT_STORAGE_PATH = Paths.get("database", "subjects.json");

    private final Path storagePath;
    private final List<SubjectItem> subjects = new CopyOnWriteArrayList<>();

    public FileSubjectRepository() {
        this(DEFAULT_STORAGE_PATH);
    }

    public FileSubjectRepository(Path storagePath) {
        this.storagePath = Objects.requireNonNull(storagePath, "storagePath must not be null");
        loadFromStorage();
    }

    private synchronized void loadFromStorage() {
        subjects.clear();
        if (Files.exists(storagePath)) {
            try {
                List<SubjectItem> loaded = MAPPER.readValue(storagePath.toFile(), new TypeReference<>() {
                });
                if (loaded != null && !loaded.isEmpty()) {
                    subjects.addAll(loaded);
                    return;
                }
            } catch (IOException e) {
                log.warn("Lỗi đọc file môn học {}: {}", storagePath, e.getMessage());
            }
        }

        subjects.add(new SubjectItem("LTM", "Lập trình mạng", "Kiến trúc máy chủ/máy trạm, giao thức mạng TCP/IP, lập trình đa luồng"));
        subjects.add(new SubjectItem("CSDL", "Cơ sở dữ liệu", "Hệ quản trị CSDL quan hệ, SQL, giao dịch ACID"));
        subjects.add(new SubjectItem("CTDL_GT", "Cấu trúc dữ liệu và giải thuật", "Cây, đồ thị, thuật toán sắp xếp và tìm kiếm"));
        subjects.add(new SubjectItem("HDH", "Hệ điều hành", "Quản lý tiến trình, bộ nhớ, luồng và vào ra"));
        subjects.add(new SubjectItem("KTMT", "Kiến trúc máy tính", "Kiến trúc bộ xử lý, tập lệnh và phân cấp nhớ"));
        saveToStorage();
    }

    public synchronized void saveToStorage() {
        try {
            Path parent = storagePath.getParent();
            if (parent != null && !Files.exists(parent)) {
                Files.createDirectories(parent);
            }
            MAPPER.writerWithDefaultPrettyPrinter().writeValue(storagePath.toFile(), subjects);
        } catch (IOException e) {
            log.error("Lỗi lưu file môn học {}: {}", storagePath, e.getMessage());
        }
    }

    @Override
    public List<SubjectItem> findAll() {
        return new ArrayList<>(subjects);
    }

    @Override
    public List<String> getSubjectNames() {
        List<String> names = new ArrayList<>(subjects.size());
        for (SubjectItem s : subjects) {
            names.add(s.getName());
        }
        return names;
    }

    @Override
    public synchronized boolean add(String code, String name, String description) {
        if (code == null || code.trim().isEmpty() || name == null || name.trim().isEmpty()) {
            return false;
        }
        String cleanCode = code.trim().toUpperCase();
        String cleanName = name.trim();

        for (SubjectItem s : subjects) {
            if (cleanCode.equalsIgnoreCase(s.getCode()) || cleanName.equalsIgnoreCase(s.getName())) {
                return false;
            }
        }

        subjects.add(new SubjectItem(cleanCode, cleanName, description != null ? description.trim() : ""));
        saveToStorage();
        return true;
    }

    @Override
    public synchronized boolean delete(String code) {
        if (code == null) {
            return false;
        }
        boolean removed = subjects.removeIf(s -> code.equalsIgnoreCase(s.getCode()));
        if (removed) {
            saveToStorage();
        }
        return removed;
    }

    @Override
    public synchronized boolean mergeFromQuestionSubjects(Collection<String> foundSubjects) {
        if (foundSubjects == null || foundSubjects.isEmpty()) {
            return false;
        }
        boolean changed = false;
        for (String subjName : foundSubjects) {
            if (subjName == null || subjName.trim().isEmpty()) {
                continue;
            }
            String trimmed = subjName.trim();
            boolean exists = false;
            for (SubjectItem s : subjects) {
                if (trimmed.equalsIgnoreCase(s.getName())) {
                    exists = true;
                    break;
                }
            }
            if (!exists) {
                String code = "SUBJ_" + (subjects.size() + 1);
                subjects.add(new SubjectItem(code, trimmed, "Môn học từ ngân hàng câu hỏi"));
                changed = true;
            }
        }
        if (changed) {
            saveToStorage();
        }
        return changed;
    }
}
