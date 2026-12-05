package cn.guangji.product;

import cn.guangji.credits.AiRateLimiter;
import cn.guangji.credits.AiTaskRunner;
import cn.guangji.credits.AiTaskService;
import cn.guangji.credits.QwenImageGateway;
import cn.guangji.security.AuthenticatedUser;
import cn.guangji.security.AuthenticationFilter;
import cn.guangji.storage.ImageStore;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.*;

@RestController
@Profile("mysql")
@RequestMapping({"/api/v1/my-methods/{id}/versions/{version}/reference-image",
    "/api/v1/plan-references/{source}/{id}/{version}/{plan}"})
public class PersonalMethodReferenceController {
    private static final Logger log = LoggerFactory.getLogger(PersonalMethodReferenceController.class);
    private static final int MAX_IMAGE_BYTES = 8 * 1024 * 1024;
    private record Slot(long owner, String source, int plan, String hash, String prompt) {
        Object[] args() { return new Object[]{owner, source, plan, hash}; }
    }
    public record DraftText(String title, String goal) {}
    private final JdbcTemplate db;
    private final TransactionTemplate tx;
    private final ObjectMapper json;
    private final AiTaskService tasks;
    private final AiTaskRunner runner;
    private final AiRateLimiter rateLimiter;
    private final QwenImageGateway gateway;
    private final ImageStore storage;

    public PersonalMethodReferenceController(JdbcTemplate db, TransactionTemplate tx, ObjectMapper json,
            AiTaskService tasks, AiTaskRunner runner, AiRateLimiter rateLimiter, QwenImageGateway gateway,
            ImageStore storage) {
        this.db = db;
        this.tx = tx;
        this.json = json;
        this.tasks = tasks;
        this.runner = runner;
        this.rateLimiter = rateLimiter;
        this.gateway = gateway;
        this.storage = storage;
    }

    public record Reference(String status, String errorMessage) {}
    private record Generation(long taskId, AiTaskService.Input input) {}
    private record Image(byte[] bytes, String mime, String extension) {}

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<?> responseError(ResponseStatusException error) {
        return ResponseEntity.status(error.getStatusCode()).body(Map.of("message", error.getReason()));
    }


    @RequestMapping(method = {RequestMethod.GET, RequestMethod.POST}, path = "/status")
    public Reference lookup(@PathVariable Map<String,String> path, @RequestBody(required=false) DraftText edit, HttpServletRequest request) {
        return status(find(resolve(path, owner(request), edit)));
    }

    @GetMapping
    public Reference status(@PathVariable Map<String,String> path, HttpServletRequest request) {
        return lookup(path, null, request);
    }

    @RequestMapping(method = {RequestMethod.GET, RequestMethod.POST}, path = "/file")
    public ResponseEntity<?> image(@PathVariable Map<String,String> path, @RequestBody(required=false) DraftText edit, HttpServletRequest request) {
        var row = find(resolve(path, owner(request), edit));
        if (!(row.get("storage_key") instanceof String key)) return ResponseEntity.notFound().build();
        var file = storage.readable(key);
        return file == null ? ResponseEntity.notFound().build() : ResponseEntity.ok()
            .contentType(MediaType.parseMediaType((String) row.get("mime_type")))
            .header("Cache-Control", "private, no-store").body(file);
    }

    @PostMapping
    public Reference create(@PathVariable Map<String,String> path, @RequestBody(required=false) DraftText edit,
            @RequestHeader("Idempotency-Key") String key, HttpServletRequest request) {
        if (!key.matches("[A-Za-z0-9_-]{16,100}")) throw new ResponseStatusException(BAD_REQUEST, "幂等键无效");
        Slot slot = resolve(path, owner(request), edit);
        Generation generation = tx.execute(transaction -> {
            db.update("""
                INSERT INTO plan_reference_images(owner_id,source_key,plan_no,content_hash)
                VALUES(?,?,?,?) ON DUPLICATE KEY UPDATE plan_no=VALUES(plan_no)
                """, slot.args());
            String state = status(find(slot)).status();
            if ("QUEUED".equals(state) || "RUNNING".equals(state) || "SUCCEEDED".equals(state)) return null;
            if (!gateway.configured()) throw new ResponseStatusException(SERVICE_UNAVAILABLE, "AI 生图服务尚未配置");
            if (!rateLimiter.allow(slot.owner())) throw new ResponseStatusException(TOO_MANY_REQUESTS, "生成请求过于频繁，请稍后再试");
            var input = new AiTaskService.Input("METHOD_REFERENCE", slot.prompt(), slot.source() + ":" + slot.plan(), "");
            var reserved = tasks.reserve(slot.owner(), key, input);
            if (reserved.error() != null) throw new ResponseStatusException(CONFLICT,
                "INSUFFICIENT".equals(reserved.error()) ? "AI 额度不足" : "请重新发起生成请求");
            if (!reserved.created()) return null;
            db.update("""
                UPDATE plan_reference_images SET task_id=? WHERE owner_id=? AND source_key=? AND plan_no=? AND content_hash=?
                """, reserved.id(), slot.owner(), slot.source(), slot.plan(), slot.hash());
            return new Generation(reserved.id(), input);
        });
        if (generation != null && !runner.submit(() -> generate(generation))) tasks.settle(generation.taskId(), null);
        return status(find(slot));
    }

    private void generate(Generation generation) {
        long taskId = generation.taskId();
        String key = null;
        boolean attached = false;
        try {
            if (!tasks.start(taskId)) return;
            Image image = identify(gateway.generateMethodReference(generation.input().scene(), MAX_IMAGE_BYTES));
            key = storage.write(image.bytes(), image.extension());
            String stored = key;
            attached = Boolean.TRUE.equals(tx.execute(transaction -> {
                tasks.settle(taskId, "拍摄参考图已生成");
                return db.update("""
                    UPDATE plan_reference_images r JOIN ai_tasks t ON t.id=r.task_id
                    SET r.storage_key=?,r.mime_type=? WHERE r.task_id=? AND t.status='SUCCEEDED'
                    """, stored, image.mime(), taskId) == 1;
            }));
        } catch (Exception error) {
            log.warn("Method reference task {} failed: {}", taskId, error.getClass().getSimpleName());
            tasks.settle(taskId, null);
        } finally {
            if (key != null && !attached) {
                try { storage.delete(key); }
                catch (IOException error) { log.warn("Could not remove unattached reference for task {}", taskId); }
            }
        }
    }

    private static Image identify(byte[] bytes) throws IOException {
        if (bytes.length < 8) throw new IOException("Invalid image size");
        if ((bytes[0] & 255) == 137 && bytes[1] == 'P' && bytes[2] == 'N' && bytes[3] == 'G') {
            return new Image(bytes, "image/png", "png");
        }
        if ((bytes[0] & 255) == 255 && (bytes[1] & 255) == 216 && (bytes[2] & 255) == 255) {
            return new Image(bytes, "image/jpeg", "jpg");
        }
        throw new IOException("Unsupported image format");
    }

    private Slot resolve(Map<String,String> path, long owner, DraftText edit) {
        long id = Long.parseLong(path.get("id"));
        int version = Integer.parseInt(path.get("version"));
        int number = Integer.parseInt(path.getOrDefault("plan", "1"));
        String source = path.getOrDefault("source", "method");
        String sql = switch (source) {
            case "method" -> """
                SELECT v.content_json content, v.reference_source origin FROM personal_photo_method_versions v
                JOIN personal_photo_methods m ON m.id=v.method_id
                WHERE m.id=? AND m.owner_id=? AND m.deleted_at IS NULL AND v.version=?
                """;
            case "assistant" -> """
                SELECT m.content_json content FROM photo_assistant_messages m JOIN photo_assistant_conversations c ON c.id=m.conversation_id
                WHERE m.id=? AND c.user_id=? AND c.deleted_at IS NULL AND m.role='ASSISTANT' AND m.status='SUCCEEDED' AND 1=?
                """;
            case "draft" -> """
                SELECT result_text content FROM ai_tasks WHERE id=? AND user_id=? AND status='SUCCEEDED'
                AND kind IN ('METHOD_COMPOSE','METHOD_REVISE') AND 1=?
                """;
            default -> throw new ResponseStatusException(NOT_FOUND, "方案不存在");
        };
        var rows = db.queryForList(sql, id, owner, version);
        if (rows.isEmpty()) throw new ResponseStatusException(NOT_FOUND, "方案不存在");
        JsonNode content;
        try { content = json.readTree(String.valueOf(rows.get(0).get("content"))); }
        catch (IOException error) { throw new IllegalStateException("无法读取方案", error); }
        if (edit != null && "draft".equals(source)) {
            if (edit.title()==null || edit.title().length()>160 || edit.goal()==null || edit.goal().length()>1000)
                throw new ResponseStatusException(BAD_REQUEST, "草稿文字无效");
            var draft = (com.fasterxml.jackson.databind.node.ObjectNode) content;
            draft.put("title", edit.title());
            draft.put("goal", edit.goal());
        }
        String origin = switch(source) {
            case "assistant" -> "A" + id;
            case "draft" -> "D" + id;
            default -> rows.get(0).get("origin") instanceof String saved ? saved : "M" + id + "V" + version;
        };
        var selected = PhotoPlan.select(content, number);
        String prompt = selected.prompt(content.path("goal").asText(content.path("recommendation").asText()));
        if (origin.startsWith("D")) prompt = "拍法：" + content.path("title").asText() + "\n" + prompt;
        String hash = origin.startsWith("M") ? "" : java.util.HexFormat.of().formatHex(
            org.springframework.util.DigestUtils.md5Digest(prompt.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        return new Slot(owner, origin, number, hash, prompt);
    }

    private Map<String,Object> find(Slot slot) {
        var rows = db.queryForList("""
            SELECT r.storage_key,r.mime_type,t.status,t.error_message FROM plan_reference_images r
            LEFT JOIN ai_tasks t ON t.id=r.task_id WHERE r.owner_id=? AND r.source_key=? AND r.plan_no=? AND r.content_hash=?
            """,slot.args());
        return rows.isEmpty() ? Map.of() : rows.get(0);
    }

    private static Reference status(Map<String, Object> row) {
        String state = row.get("status") instanceof String value ? value : "NONE";
        return new Reference(state, (String) row.get("error_message"));
    }

    private static long owner(HttpServletRequest request) {
        return ((AuthenticatedUser) request.getAttribute(AuthenticationFilter.USER)).id();
    }
}
