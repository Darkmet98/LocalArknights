package com.hypergryph.arknights.game;

import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;
import com.hypergryph.arknights.ArknightsApplication;
import com.hypergryph.arknights.core.dao.userDao;
import com.hypergryph.arknights.core.pojo.Account;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.List;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

/**
 * G-03: novedades del cliente 38.7.61 — arkhub (8), arkodc (5) y
 * /troop/SpecialOperatorUnlockNode.
 */
@RestController
public class g03Compat {

    private static volatile JSONObject SPECIAL_OPERATOR_TABLE = null;

    private static JSONObject soTable() {
        if (SPECIAL_OPERATOR_TABLE == null) {
            synchronized (g03Compat.class) {
                if (SPECIAL_OPERATOR_TABLE == null) {
                    try {
                        String path = System.getProperty("user.dir") + "/data/excel/special_operator_table.json";
                        SPECIAL_OPERATOR_TABLE = JSONObject.parseObject(
                                new String(Files.readAllBytes(Paths.get(path)), StandardCharsets.UTF_8));
                    } catch (Exception e) {
                        ArknightsApplication.LOGGER.warn("[g03Compat] 读取 special_operator_table.json 失败: {}", e.toString());
                        SPECIAL_OPERATOR_TABLE = new JSONObject(true);
                    }
                }
            }
        }
        return SPECIAL_OPERATOR_TABLE;
    }

    private static JSONObject emptyDelta() {
        JSONObject pdd = new JSONObject(true);
        pdd.put("modified", new JSONObject(true));
        pdd.put("deleted", new JSONObject(true));
        return pdd;
    }

    private static JSONObject okResponse(JSONObject modified) {
        JSONObject pdd = new JSONObject(true);
        pdd.put("modified", modified == null ? new JSONObject(true) : modified);
        pdd.put("deleted", new JSONObject(true));
        JSONObject out = new JSONObject(true);
        out.put("result", 0);
        out.put("playerDataDelta", pdd);
        return out;
    }

    private static JSONObject errorOf(String message) {
        JSONObject bad = new JSONObject(true);
        bad.put("result", 1);
        bad.put("error", message);
        bad.put("playerDataDelta", emptyDelta());
        return bad;
    }

    private static Account accountOf(String secret, HttpServletResponse response) {
        if (secret == null) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            return null;
        }
        List<Account> accounts = userDao.queryAccountBySecret(secret);
        if (accounts == null || accounts.size() != 1) {
            return null;
        }
        if (accounts.get(0).getBan() == 1L) {
            response.setStatus(500);
            return null;
        }
        return accounts.get(0);
    }

    private static Account reload(Long uid) {
        List<Account> l = userDao.queryAccountByUid(uid);
        return l == null || l.isEmpty() ? null : l.get(0);
    }

    private static JSONObject ensureObject(JSONObject parent, String key) {
        JSONObject o = parent.getJSONObject(key);
        if (o == null) {
            o = new JSONObject(true);
            parent.put(key, o);
        }
        return o;
    }

    // ------------------------------------------------ SpecialOperatorUnlockNode

    @PostMapping(value = {"/troop/SpecialOperatorUnlockNode"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject specialOperatorUnlockNode(@RequestHeader(value = "secret", required = false) String secret,
                                                @RequestBody(required = false) JSONObject body,
                                                HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /troop/SpecialOperatorUnlockNode");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        String instId = body == null ? null : body.getString("instId");
        String nodeId = body == null ? null : body.getString("nodeId");
        if (instId == null || instId.isEmpty() || nodeId == null || nodeId.isEmpty()) {
            return errorOf("instId/nodeId 不能为空");
        }
        final String instFinal = instId;
        final String nodeFinal = nodeId;
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject troop = ensureObject(userData, "troop");
            JSONObject chars = ensureObject(troop, "chars");
            JSONObject ch = chars.getJSONObject(instFinal);
            String charId = ch == null ? null : ch.getString("charId");
            if (charId == null) {
                return errorOf("未知的 instId: " + instFinal);
            }
            JSONObject so = soTable();
            JSONObject basic = so.getJSONObject("operatorBasicData");
            if (basic == null || !basic.containsKey(charId)) {
                return errorOf("不是特殊干员: " + charId);
            }
            JSONObject detail = so.getJSONObject("operatorDetailData");
            JSONObject d = detail == null ? null : detail.getJSONObject(charId);
            JSONObject unlockData = d == null ? null : d.getJSONObject("nodeUnlockData");
            JSONObject nodeDef = unlockData == null ? null : unlockData.getJSONObject(nodeFinal);
            if (nodeDef == null) {
                return errorOf("未知的 nodeId: " + nodeFinal);
            }
            String nodeType = nodeDef.getString("nodeType");
            if (nodeType == null) {
                nodeType = "UNKNOWN";
            }
            JSONObject spOperator = ensureObject(troop, "spOperator");
            JSONObject charMap = ensureObject(spOperator, charId);
            JSONObject typeMap = ensureObject(charMap, nodeType);
            JSONObject node = new JSONObject(true);
            node.put("id", nodeFinal);
            node.put("state", 1);
            node.put("type", nodeType);
            typeMap.put(nodeFinal, node);
            userDao.setUserData(uid, userData);
            JSONObject spDelta = new JSONObject(true);
            JSONObject charDelta = new JSONObject(true);
            JSONObject typeDelta = new JSONObject(true);
            typeDelta.put(nodeFinal, node);
            charDelta.put(nodeType, typeDelta);
            spDelta.put(charId, charDelta);
            JSONObject troopDelta = new JSONObject(true);
            troopDelta.put("spOperator", spDelta);
            JSONObject modified = new JSONObject(true);
            modified.put("troop", troopDelta);
            ArknightsApplication.LOGGER.info("[g03Compat] SO unlock uid={} char={} type={} node={}",
                    uid, charId, nodeType, nodeFinal);
            return okResponse(modified);
        }
    }

    // -------------------------------------------------------------------- arkhub

    private static JSONObject ensureArkhubState(JSONObject userData, String activityId) {
        JSONObject activityRoot = ensureObject(userData, "activity");
        JSONObject arkHub = ensureObject(activityRoot, "ARK_HUB");
        JSONObject state = arkHub.getJSONObject(activityId);
        if (state == null) {
            state = new JSONObject(true);
            state.put("coin", 0);
            state.put("secretary", "");
            state.put("secretarySkinId", "");
            state.put("secretarySkinSp", false);
            state.put("protectTs", 0);
            state.put("squads", new JSONArray());
            state.put("globalBan", false);
            JSONObject scene = new JSONObject(true);
            scene.put("lastMate", new JSONArray());
            state.put("scene", scene);
            arkHub.put(activityId, state);
        }
        return state;
    }

    private static JSONObject arkhubDelta(String activityId, JSONObject stateDelta) {
        JSONObject ark = new JSONObject(true);
        ark.put(activityId, stateDelta);
        JSONObject activityDelta = new JSONObject(true);
        activityDelta.put("ARK_HUB", ark);
        JSONObject modified = new JSONObject(true);
        modified.put("activity", activityDelta);
        return modified;
    }

    @PostMapping(value = {"/activity/arkhub/syncInfo"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject arkhubSyncInfo(@RequestHeader(value = "secret", required = false) String secret,
                                     @RequestBody(required = false) JSONObject body,
                                     HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/arkhub/syncInfo");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        JSONObject info = new JSONObject(true);
        // Este servidor no expone el relay en tiempo real del hall: endpoint vacío.
        info.put("endpoint", "");
        info.put("port", 0);
        JSONObject out = okResponse(new JSONObject(true));
        out.put("arkhubInfo", info);
        return out;
    }

    @PostMapping(value = {"/activity/arkhub/setSecretary"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject arkhubSetSecretary(@RequestHeader(value = "secret", required = false) String secret,
                                         @RequestBody(required = false) JSONObject body,
                                         HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/arkhub/setSecretary");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        String activityId = body == null ? null : body.getString("activityId");
        String secretary = body == null ? null : body.getString("secretary");
        if (activityId == null || activityId.isEmpty() || secretary == null || secretary.isEmpty()) {
            return errorOf("activityId/secretary 不能为空");
        }
        String skinId = body.getString("secretarySkinId");
        boolean skinSp = body.getBooleanValue("secretarySkinSp");
        final String actFinal = activityId;
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = ensureArkhubState(userData, actFinal);
            state.put("secretary", secretary);
            state.put("secretarySkinId", skinId == null ? "" : skinId);
            state.put("secretarySkinSp", skinSp);
            userDao.setUserData(uid, userData);
            JSONObject stDelta = new JSONObject(true);
            stDelta.put("secretary", secretary);
            stDelta.put("secretarySkinId", state.getString("secretarySkinId"));
            stDelta.put("secretarySkinSp", skinSp);
            JSONObject out = okResponse(arkhubDelta(actFinal, stDelta));
            out.put("result", 0);
            return out;
        }
    }

    @PostMapping(value = {"/activity/arkhub/enterHall"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject arkhubEnterHall(@RequestHeader(value = "secret", required = false) String secret,
                                      @RequestBody(required = false) JSONObject body,
                                      HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/arkhub/enterHall");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        String activityId = body == null ? null : body.getString("activityId");
        if (activityId == null || activityId.isEmpty()) {
            return errorOf("activityId 不能为空");
        }
        final String actFinal = activityId;
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = ensureArkhubState(userData, actFinal);
            long now = System.currentTimeMillis() / 1000L;
            state.put("protectTs", now);
            userDao.setUserData(uid, userData);
            JSONObject stDelta = new JSONObject(true);
            stDelta.put("protectTs", now);
            JSONObject out = okResponse(arkhubDelta(actFinal, stDelta));
            out.put("result", 0);
            out.put("endpoint", "");
            out.put("port", 0);
            return out;
        }
    }

    @PostMapping(value = {"/activity/arkhub/setSquad"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject arkhubSetSquad(@RequestHeader(value = "secret", required = false) String secret,
                                     @RequestBody(required = false) JSONObject body,
                                     HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/arkhub/setSquad");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        String activityId = body == null ? null : body.getString("activityId");
        int index = body == null ? 0 : body.getIntValue("index");
        JSONArray slots = body == null ? null : body.getJSONArray("slots");
        if (activityId == null || activityId.isEmpty() || slots == null || index < 0) {
            return errorOf("activityId/slots 无效");
        }
        JSONArray cleanSlots = new JSONArray();
        for (int i = 0; i < slots.size(); i++) {
            JSONObject s = slots.getJSONObject(i);
            if (s == null) {
                continue;
            }
            JSONObject one = new JSONObject(true);
            if (s.containsKey("charInstId")) {
                one.put("charInstId", s.getIntValue("charInstId"));
            }
            if (s.containsKey("skillIndex")) {
                one.put("skillIndex", s.getIntValue("skillIndex"));
            }
            if (s.containsKey("currentEquip")) {
                one.put("currentEquip", s.getString("currentEquip"));
            }
            if (s.containsKey("currentTmpl")) {
                one.put("currentTmpl", s.getString("currentTmpl"));
            }
            cleanSlots.add(one);
        }
        final String actFinal = activityId;
        final int idxFinal = index;
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject state = ensureArkhubState(userData, actFinal);
            JSONArray squads = state.getJSONArray("squads");
            if (squads == null) {
                squads = new JSONArray();
                state.put("squads", squads);
            }
            while (squads.size() <= idxFinal) {
                JSONObject empty = new JSONObject(true);
                empty.put("name", "");
                empty.put("slots", new JSONArray());
                squads.add(empty);
            }
            JSONObject sq = new JSONObject(true);
            JSONObject old = squads.getJSONObject(idxFinal);
            sq.put("name", old == null ? "" : old.getString("name"));
            sq.put("slots", cleanSlots);
            squads.set(idxFinal, sq);
            userDao.setUserData(uid, userData);
            JSONObject stDelta = new JSONObject(true);
            stDelta.put("squads", squads);
            return okResponse(arkhubDelta(actFinal, stDelta));
        }
    }

    @PostMapping(value = {"/activity/arkhub/savePixelArt"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject arkhubSavePixelArt(@RequestHeader(value = "secret", required = false) String secret,
                                         @RequestBody(required = false) JSONObject body,
                                         HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/arkhub/savePixelArt");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        JSONObject brief = body == null ? null : body.getJSONObject("brief");
        String activityId = brief == null ? null : brief.getString("activityId");
        String token = brief == null ? null : brief.getString("token");
        if (activityId == null || activityId.isEmpty() || token == null) {
            return errorOf("brief.activityId/brief.token 不能为空");
        }
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject lib = userData.getJSONObject("arkhubPixelArts");
            if (lib == null) {
                lib = new JSONObject(true);
                userData.put("arkhubPixelArts", lib);
            }
            long artId = System.currentTimeMillis();
            while (lib.containsKey(String.valueOf(artId))) {
                artId++;
            }
            JSONObject entry = new JSONObject(true);
            entry.put("activityId", activityId);
            entry.put("token", token);
            entry.put("ts", artId);
            lib.put(String.valueOf(artId), entry);
            userDao.setUserData(uid, userData);
            JSONObject modified = new JSONObject(true);
            JSONObject libDelta = new JSONObject(true);
            libDelta.put(String.valueOf(artId), entry);
            modified.put("arkhubPixelArts", libDelta);
            JSONObject out = okResponse(modified);
            out.put("pixelArtId", artId);
            return out;
        }
    }

    @PostMapping(value = {"/activity/arkhub/getPixelArt"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject arkhubGetPixelArt(@RequestHeader(value = "secret", required = false) String secret,
                                        @RequestBody(required = false) JSONObject body,
                                        HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/arkhub/getPixelArt");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        JSONArray ids = body == null ? null : body.getJSONArray("pixelArtIds");
        JSONObject arts = new JSONObject(true);
        if (ids != null) {
            for (int i = 0; i < ids.size(); i++) {
                String id = ids.getString(i);
                if (id == null) {
                    continue;
                }
                JSONObject info = new JSONObject(true);
                // No hay CDN de pixel art: URL vacía, no baneado.
                info.put("url", "");
                info.put("isBanned", false);
                arts.put(id, info);
            }
        }
        JSONObject out = okResponse(new JSONObject(true));
        out.put("pixelArts", arts);
        return out;
    }

    @PostMapping(value = {"/activity/arkhub/getFriendUidList"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject arkhubGetFriendUidList(@RequestHeader(value = "secret", required = false) String secret,
                                             @RequestBody(required = false) JSONObject body,
                                             HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/arkhub/getFriendUidList");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        JSONObject out = okResponse(new JSONObject(true));
        out.put("friendUidList", new JSONArray());
        return out;
    }

    @PostMapping(value = {"/activity/arkhub/report"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject arkhubReport(@RequestHeader(value = "secret", required = false) String secret,
                                   @RequestBody(required = false) JSONObject body,
                                   HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/arkhub/report");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        // 举报 sin backend de moderación: se acepta y se registra en log.
        return okResponse(new JSONObject(true));
    }

    // -------------------------------------------------------------------- arkodc

    private static JSONObject ensureArkOdcTopic(JSONObject userData, String topicId) {
        JSONObject arkodc = ensureObject(userData, "arkodc");
        JSONObject topics = ensureObject(arkodc, "topics");
        JSONObject topic = topics.getJSONObject(topicId);
        if (topic == null) {
            topic = new JSONObject(true);
            topic.put("varSeqs", new JSONObject(true));
            topic.put("rewards", new JSONObject(true));
            JSONObject pos = new JSONObject(true);
            pos.put("x", 0.0f);
            pos.put("y", 0.0f);
            pos.put("z", 0.0f);
            topic.put("position", pos);
            topics.put(topicId, topic);
        }
        return topic;
    }

    private static JSONObject arkodcDelta(String topicId, JSONObject topicDelta) {
        JSONObject topicsDelta = new JSONObject(true);
        topicsDelta.put(topicId, topicDelta);
        JSONObject odc = new JSONObject(true);
        odc.put("topics", topicsDelta);
        JSONObject modified = new JSONObject(true);
        modified.put("arkodc", odc);
        return modified;
    }

    @PostMapping(value = {"/arkodc/savePosition"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject arkodcSavePosition(@RequestHeader(value = "secret", required = false) String secret,
                                         @RequestBody(required = false) JSONObject body,
                                         HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /arkodc/savePosition");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        String topicId = body == null ? null : body.getString("topicId");
        if (topicId == null || topicId.isEmpty()) {
            return errorOf("topicId 不能为空");
        }
        float x = body.getFloatValue("x");
        float y = body.getFloatValue("y");
        float z = body.getFloatValue("z");
        final String topicFinal = topicId;
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject topic = ensureArkOdcTopic(userData, topicFinal);
            JSONObject pos = new JSONObject(true);
            pos.put("x", x);
            pos.put("y", y);
            pos.put("z", z);
            topic.put("position", pos);
            userDao.setUserData(uid, userData);
            JSONObject topicDelta = new JSONObject(true);
            topicDelta.put("position", pos);
            return okResponse(arkodcDelta(topicFinal, topicDelta));
        }
    }

    @PostMapping(value = {"/arkodc/restart"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject arkodcRestart(@RequestHeader(value = "secret", required = false) String secret,
                                    @RequestBody(required = false) JSONObject body,
                                    HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /arkodc/restart");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        String topicId = body == null ? null : body.getString("topicId");
        if (topicId == null || topicId.isEmpty()) {
            return errorOf("topicId 不能为空");
        }
        final String topicFinal = topicId;
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject topic = ensureArkOdcTopic(userData, topicFinal);
            JSONObject varSeqs = new JSONObject(true);
            JSONObject rewards = new JSONObject(true);
            JSONObject pos = new JSONObject(true);
            pos.put("x", 0.0f);
            pos.put("y", 0.0f);
            pos.put("z", 0.0f);
            topic.put("varSeqs", varSeqs);
            topic.put("rewards", rewards);
            topic.put("position", pos);
            userDao.setUserData(uid, userData);
            JSONObject topicDelta = new JSONObject(true);
            topicDelta.put("varSeqs", varSeqs);
            topicDelta.put("rewards", rewards);
            topicDelta.put("position", pos);
            return okResponse(arkodcDelta(topicFinal, topicDelta));
        }
    }

    @PostMapping(value = {"/arkodc/triggerInteraction"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject arkodcTriggerInteraction(@RequestHeader(value = "secret", required = false) String secret,
                                               @RequestBody(required = false) JSONObject body,
                                               HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /arkodc/triggerInteraction");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        String topicId = body == null ? null : body.getString("topicId");
        if (topicId == null || topicId.isEmpty()) {
            return errorOf("topicId 不能为空");
        }
        String operationId = body.getString("operationId");
        String actorId = body.getString("actorId");
        String awardId = body.getString("awardId");
        final String topicFinal = topicId;
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject topic = ensureArkOdcTopic(userData, topicFinal);
            JSONObject topicDelta = new JSONObject(true);
            if (awardId != null && !awardId.isEmpty()) {
                JSONObject rewards = ensureObject(topic, "rewards");
                rewards.put(awardId, 1);
                JSONObject rewardsDelta = new JSONObject(true);
                rewardsDelta.put(awardId, 1);
                topicDelta.put("rewards", rewardsDelta);
            }
            if (operationId != null && !operationId.isEmpty()) {
                JSONObject varSeqs = ensureObject(topic, "varSeqs");
                int cur = varSeqs.getIntValue(operationId);
                varSeqs.put(operationId, cur + 1);
                JSONObject varsDelta = new JSONObject(true);
                varsDelta.put(operationId, cur + 1);
                topicDelta.put("varSeqs", varsDelta);
            }
            userDao.setUserData(uid, userData);
            ArknightsApplication.LOGGER.info("[g03Compat] arkodc interaction uid={} topic={} op={} actor={} award={}",
                    uid, topicFinal, operationId, actorId, awardId);
            if (topicDelta.isEmpty()) {
                return emptyOk();
            }
            return okResponse(arkodcDelta(topicFinal, topicDelta));
        }
    }

    private static JSONObject emptyOk() {
        return okResponse(new JSONObject(true));
    }

    @PostMapping(value = {"/arkodc/battleStart"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject arkodcBattleStart(@RequestHeader(value = "secret", required = false) String secret,
                                        @RequestBody(required = false) JSONObject body,
                                        HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /arkodc/battleStart");
        JSONObject res = new quest().BattleStart(secret, body, response, request);
        return attachArkOdcTopic(secret, body, res);
    }

    @PostMapping(value = {"/arkodc/battleFinish"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject arkodcBattleFinish(@RequestHeader(value = "secret", required = false) String secret,
                                         @RequestBody(required = false) JSONObject body,
                                         HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /arkodc/battleFinish");
        JSONObject res = new quest().BattleFinish(secret, body, response, request);
        return attachArkOdcTopic(secret, body, res);
    }

    /** Tras delegar en quest.battleStart/Finish, asegura arkodc.topics[topicId] y lo añade al delta. */
    private JSONObject attachArkOdcTopic(String secret, JSONObject body, JSONObject res) {
        String topicId = body == null ? null : body.getString("topicId");
        if (topicId == null || topicId.isEmpty() || res == null) {
            return res;
        }
        Account acc = accountOf(secret, null);
        if (acc == null) {
            return res;
        }
        final Long uid = acc.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return res;
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject topic = ensureArkOdcTopic(userData, topicId);
            userDao.setUserData(uid, userData);
            JSONObject pdd = res.getJSONObject("playerDataDelta");
            if (pdd == null) {
                pdd = emptyDelta();
                res.put("playerDataDelta", pdd);
            }
            JSONObject modified = pdd.getJSONObject("modified");
            if (modified == null) {
                modified = new JSONObject(true);
                pdd.put("modified", modified);
            }
            JSONObject odc = ensureObject(modified, "arkodc");
            JSONObject topics = ensureObject(odc, "topics");
            topics.put(topicId, topic);
        }
        return res;
    }
}
