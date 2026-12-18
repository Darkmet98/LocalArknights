package com.hypergryph.arknights.game;

import com.alibaba.fastjson.JSONObject;
import com.hypergryph.arknights.ArknightsApplication;
import com.hypergryph.arknights.core.dao.userDao;
import com.hypergryph.arknights.core.pojo.Account;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 特殊干员（Special Operator，38.7.61 客户端新增）的兼容端点。
 *
 * <p>/troop/pinSpecialOperator：请求体 {@code {"instId":"..."}}（See ChangePinnedSpecialOperatorRequest），
 * 把该干员钉为任务面板上的特殊干员：写 {@code mission.pinnedSpecialOperator} = charId。
 * 响应 PlayerDeltaResponse（playerDataDelta）。找不到 instId 时不改存档、返回空增量。
 */
@RestController
@RequestMapping({"/troop"})
public class specialOperatorCompat {

    private static final Logger LOGGER = LogManager.getLogger();

    /** 合法特殊干员 charId 集合（special_operator_table.json → operatorBasicData 的键）。 */
    private static volatile Set<String> SO_CHARS = null;

    private static boolean isSpecialOperator(String charId) {
        if (charId == null) {
            return false;
        }
        if (SO_CHARS == null) {
            synchronized (specialOperatorCompat.class) {
                if (SO_CHARS == null) {
                    Set<String> set = new HashSet<>();
                    try {
                        String path = System.getProperty("user.dir") + "/data/excel/special_operator_table.json";
                        JSONObject t = JSONObject.parseObject(
                                new String(Files.readAllBytes(Paths.get(path)), StandardCharsets.UTF_8));
                        JSONObject basic = t == null ? null : t.getJSONObject("operatorBasicData");
                        if (basic != null) {
                            set.addAll(basic.keySet());
                        }
                    } catch (Exception e) {
                        LOGGER.warn("[specialOperatorCompat] 读取 special_operator_table.json 失败: {}", e.toString());
                    }
                    SO_CHARS = set;
                }
            }
        }
        return SO_CHARS.contains(charId);
    }

    private static JSONObject emptyDelta() {
        JSONObject playerDataDelta = new JSONObject(true);
        playerDataDelta.put("modified", new JSONObject(true));
        playerDataDelta.put("deleted", new JSONObject(true));
        JSONObject out = new JSONObject(true);
        out.put("playerDataDelta", playerDataDelta);
        return out;
    }

    @PostMapping(value = {"/pinSpecialOperator"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject pinSpecialOperator(@RequestHeader(value = "secret", required = false) String secret,
                                         @RequestBody(required = false) JSONObject JsonBody,
                                         HttpServletResponse response,
                                         HttpServletRequest request) {
        String clientIp = ArknightsApplication.getIpAddr(request);
        LOGGER.info("[" + "/" + clientIp + "] /troop/pinSpecialOperator");
        if (secret == null) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            return null;
        }
        List<Account> accounts = userDao.queryAccountBySecret(secret);
        if (accounts == null || accounts.size() != 1) {
            return emptyDelta();
        }
        Long uid = accounts.get(0).getUid();
        String instId = JsonBody == null ? null : JsonBody.getString("instId");
        synchronized (ArknightsApplication.userLock(uid)) {
            accounts = userDao.queryAccountBySecret(secret);
            if (accounts == null || accounts.size() != 1) {
                return emptyDelta();
            }
            Account account = accounts.get(0);
            JSONObject userData = JSONObject.parseObject(account.getUser());
            JSONObject troop = userData.getJSONObject("troop");
            JSONObject chars = troop == null ? null : troop.getJSONObject("chars");
            String charId = null;
            if (chars != null && instId != null) {
                JSONObject c = chars.getJSONObject(instId);
                if (c != null) {
                    charId = c.getString("charId");
                }
            }
            JSONObject mission = userData.getJSONObject("mission");
            if (mission == null) {
                mission = new JSONObject(true);
                userData.put("mission", mission);
            }
            String before = mission.getString("pinnedSpecialOperator");
            if (!isSpecialOperator(charId) || charId.equals(before)) {
                return emptyDelta();
            }
            mission.put("pinnedSpecialOperator", charId);
            userDao.setUserData(uid, userData);
            JSONObject modified = new JSONObject(true);
            modified.put("mission", mission);
            JSONObject playerDataDelta = new JSONObject(true);
            playerDataDelta.put("modified", modified);
            playerDataDelta.put("deleted", new JSONObject(true));
            JSONObject out = new JSONObject(true);
            out.put("playerDataDelta", playerDataDelta);
            LOGGER.info("[specialOperatorCompat] uid={} pinnedSpecialOperator {} -> {}", uid, before, charId);
            return out;
        }
    }
}
