package com.suiyu.request;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import com.suiyu.exception.AuthException;
import java.util.LinkedHashSet;
import java.util.List;

/** 替换当前用户的全部个人标签。 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class TagsRequest {
    /** 按展示顺序提交，去重后最多 8 个，每个 1 至 12 个字符，空列表表示清空。 */
    private List<String> tags;

    // 每行保存一个标签，标签内禁止换行和控制字符。
    public String toStorage() {
        if (tags == null) throw new AuthException(400, "请提供标签列表");
        var unique = new LinkedHashSet<String>();
        for (String raw : tags) {
            String tag = raw == null ? "" : raw.strip();
            if (tag.isBlank() || tag.codePointCount(0, tag.length()) > 12
                    || tag.codePoints().anyMatch(Character::isISOControl))
                throw new AuthException(400, "每个标签需为 1 至 12 个字符，不能包含控制字符");
            unique.add(tag);
            if (unique.size() > 8) throw new AuthException(400, "最多添加 8 个标签");
        }
        return String.join("\n", unique);
    }
}
