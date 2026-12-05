package cn.guangji.product;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.ArrayList;
import java.util.List;

record PhotoPlan(String title, String description, String subject, String photographer, JsonNode shots) {
    static PhotoPlan select(JsonNode content, int number) {
        JsonNode tips = content.has("tips") ? content.path("tips") : content.path("subjectHints");
        boolean paired = tips.path(0).isObject();
        JsonNode frames = content.path("frameIdeas");
        int count = paired ? tips.size() : Math.max(1, frames.size());
        if (number < 1 || number > count) throw new IllegalArgumentException("方案不存在");
        if (paired) {
            var tip = tips.get(number - 1);
            String subject = tip.path("subject").asText();
            return new PhotoPlan(tip.path("title").asText(shortTitle(subject)), tip.path("description").asText(), subject,
                tip.path("photographer").asText(), tip.path("shots"));
        }
        var frame = frames.path(number - 1);
        return new PhotoPlan(frame.path("title").asText(content.path("title").asText()),
            frame.path("description").asText(), hints(tips), hints(content.path("photographerHints")), null);
    }

    private static String hints(JsonNode values) {
        List<String> lines = new ArrayList<>();
        for (var value : values) if (value.isTextual()) lines.add(value.asText());
        return String.join("。", lines);
    }

    private static String shortTitle(String subject) {
        String first = subject.split("[，。；！？]", 2)[0];
        return first.isBlank() ? "拍摄方案" : first.substring(0, Math.min(20, first.length()));
    }

    String prompt(String goal) {
        return "按以下方案生成一张写实摄影参考照片。从摄影者的机位呈现最终画面，表现主体位置、动作、背景边界和光线方向。人物使用虚构身份，画面无文字、箭头、拼图或水印。\n"
            + "画面目标：" + goal + "\n选定方案：" + title + "\n取景：" + description
            + "\n出镜者：" + subject + "\n拍摄者：" + photographer;
    }
}
