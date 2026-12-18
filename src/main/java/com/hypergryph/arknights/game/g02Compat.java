package com.hypergryph.arknights.game;

import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;
import com.hypergryph.arknights.ArknightsApplication;
import com.hypergryph.arknights.core.dao.userDao;
import com.hypergryph.arknights.core.pojo.Account;
import com.hypergryph.arknights.core.work.processArray;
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
 * G-02: quest / depot / gallery / activity genérica del cliente 38.7.61.
 *
 * <p>Modelos y estado deducidos de dump38 (Request/Response y clases Player*) y de
 * data/excel + data/shop/templateShop.json. Donde la tabla de recompensas no existe
 * en los datos CN del servidor (p. ej. recompensas de missionArchives), se persiste el
 * estado y se devuelve lista de items vacía sin inventarla.
 */
@RestController
public class g02Compat {

    private static volatile JSONObject STAGE_TABLE = null;
    private static volatile JSONObject ITEM_TABLE = null;
    private static volatile JSONObject SHOP_TABLE = null;

    private static JSONObject readJson(String relPath) {
        try {
            String path = System.getProperty("user.dir") + "/" + relPath;
            String raw = new String(Files.readAllBytes(Paths.get(path)), StandardCharsets.UTF_8);
            if (raw.startsWith("\uFEFF")) {
                raw = raw.substring(1);
            }
            return JSONObject.parseObject(raw);
        } catch (Exception e) {
            ArknightsApplication.LOGGER.warn("[g02Compat] 读取 {} 失败: {}", relPath, e.toString());
            return null;
        }
    }

    private static JSONObject stageTable() {
        if (STAGE_TABLE == null) {
            synchronized (g02Compat.class) {
                if (STAGE_TABLE == null) {
                    STAGE_TABLE = readJson("data/excel/stage_table.json");
                }
            }
        }
        return STAGE_TABLE;
    }

    private static JSONObject itemTable() {
        if (ITEM_TABLE == null) {
            synchronized (g02Compat.class) {
                if (ITEM_TABLE == null) {
                    ITEM_TABLE = readJson("data/excel/item_table.json");
                }
            }
        }
        return ITEM_TABLE;
    }

    private static JSONObject activityTable() {
        return simpleCompat.activityTable();
    }

    private static JSONObject shopTable() {
        if (SHOP_TABLE == null) {
            synchronized (g02Compat.class) {
                if (SHOP_TABLE == null) {
                    SHOP_TABLE = readJson("data/shop/templateShop.json");
                }
            }
        }
        return SHOP_TABLE;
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

    private static JSONObject modifiedOf(String key, JSONObject value) {
        JSONObject modified = new JSONObject(true);
        modified.put(key, value);
        return modified;
    }

    /** Da un item con processArray y devuelve el grant (para response items). */
    private static JSONObject grantItem(JSONObject userData, Long uid, String id, String type, int count) {
        JSONObject grant = new JSONObject(true);
        grant.put("id", id);
        grant.put("type", type);
        grant.put("count", count);
        processArray.handleUserDataChange(grant, userData, uid, -1, null);
        return grant;
    }

    private static void appendIfChanged(JSONObject modified, JSONObject userData,
            JSONObject statusBefore, JSONObject invBefore) {
        JSONObject statusNow = userData.getJSONObject("status");
        if (statusNow != null && (statusBefore == null
                || !statusNow.toJSONString().equals(statusBefore.toJSONString()))) {
            modified.put("status", statusNow);
        }
        JSONObject invNow = userData.getJSONObject("inventory");
        if (invNow != null && (invBefore == null
                || !invNow.toJSONString().equals(invBefore.toJSONString()))) {
            modified.put("inventory", invNow);
        }
    }

    private static JSONObject statusSnap(JSONObject userData) {
        return userData.getJSONObject("status") == null ? null
                : JSONObject.parseObject(userData.getJSONObject("status").toJSONString());
    }

    private static JSONObject invSnap(JSONObject userData) {
        return userData.getJSONObject("inventory") == null ? null
                : JSONObject.parseObject(userData.getJSONObject("inventory").toJSONString());
    }

    // ------------------------------------------------------------- quest/sixStar

    @PostMapping(value = {"/quest/editStageSixStarTag"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject editStageSixStarTag(@RequestHeader(value = "secret", required = false) String secret,
                                          @RequestBody(required = false) JSONObject body,
                                          HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /quest/editStageSixStarTag");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        String stageId = body == null ? null : body.getString("stageId");
        JSONArray selected = body == null ? null : body.getJSONArray("selected");
        if (stageId == null || stageId.isEmpty() || selected == null) {
            return errorOf("stageId/selected 不能为空");
        }
        JSONObject st = stageTable();
        if (st != null && st.getJSONObject("stages") != null
                && !st.getJSONObject("stages").containsKey(stageId)) {
            return errorOf("未知的 stageId: " + stageId);
        }
        final String stageFinal = stageId;
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject dungeon = ensureObject(userData, "dungeon");
            JSONObject sixStar = ensureObject(dungeon, "sixStar");
            JSONObject stages = ensureObject(sixStar, "stages");
            JSONObject entry = ensureObject(stages, stageFinal);
            if (!entry.containsKey("tagFinish")) {
                entry.put("tagFinish", 0);
            }
            JSONArray clean = new JSONArray();
            for (int i = 0; i < selected.size(); i++) {
                clean.add(selected.getString(i));
            }
            entry.put("tagSelected", clean);
            userDao.setUserData(uid, userData);
            JSONObject entryDelta = new JSONObject(true);
            entryDelta.put("tagSelected", clean);
            JSONObject stagesDelta = new JSONObject(true);
            stagesDelta.put(stageFinal, entryDelta);
            JSONObject sixDelta = new JSONObject(true);
            sixDelta.put("stages", stagesDelta);
            JSONObject dungeonDelta = new JSONObject(true);
            dungeonDelta.put("sixStar", sixDelta);
            return okResponse(modifiedOf("dungeon", dungeonDelta));
        }
    }

    @PostMapping(value = {"/quest/confirmSixStarReward"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject confirmSixStarReward(@RequestHeader(value = "secret", required = false) String secret,
                                           @RequestBody(required = false) JSONObject body,
                                           HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /quest/confirmSixStarReward");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        String groupId = body == null ? null : body.getString("groupId");
        JSONArray rewardIds = body == null ? null : body.getJSONArray("rewardIds");
        if (groupId == null || groupId.isEmpty() || rewardIds == null) {
            return errorOf("groupId/rewardIds 不能为空");
        }
        JSONObject st = stageTable();
        JSONObject info = st == null ? null : st.getJSONObject("sixStarMilestoneInfo");
        JSONObject groupTable = info == null ? null : info.getJSONObject(groupId);
        JSONArray tableList = groupTable == null ? null : groupTable.getJSONArray("milestoneDataList");
        if (tableList == null) {
            return errorOf("未知的 sixStar groupId: " + groupId);
        }
        final String groupFinal = groupId;
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject dungeon = ensureObject(userData, "dungeon");
            JSONObject sixStar = ensureObject(dungeon, "sixStar");
            JSONObject groups = ensureObject(sixStar, "groups");
            JSONObject group = ensureObject(groups, groupFinal);
            JSONObject rewardsState = ensureObject(group, "rewards");
            JSONObject statusBefore = statusSnap(userData);
            JSONObject invBefore = invSnap(userData);
            JSONArray items = new JSONArray();
            JSONObject rewardsDelta = new JSONObject(true);
            for (int i = 0; i < rewardIds.size(); i++) {
                String rid = rewardIds.getString(i);
                if (rid == null) {
                    continue;
                }
                JSONObject stateNode = ensureObject(rewardsState, rid);
                // PlayerSixStarMilestoneState: UNLOCK=0, FINISH=1, CONFIRMED=2
                if (stateNode.getIntValue("state") != 1) {
                    continue;
                }
                JSONObject tableEntry = null;
                for (int j = 0; j < tableList.size(); j++) {
                    JSONObject t = tableList.getJSONObject(j);
                    if (t != null && rid.equals(t.getString("id"))) {
                        tableEntry = t;
                        break;
                    }
                }
                if (tableEntry == null) {
                    continue;
                }
                JSONArray rewardList = tableEntry.getJSONArray("rewardList");
                if (rewardList != null) {
                    for (int k = 0; k < rewardList.size(); k++) {
                        JSONObject rw = rewardList.getJSONObject(k);
                        if (rw == null) {
                            continue;
                        }
                        JSONObject grant = grantItem(userData, uid, rw.getString("id"),
                                rw.getString("type"), rw.getIntValue("count"));
                        items.add(grant);
                    }
                }
                stateNode.put("state", 2);
                JSONObject one = new JSONObject(true);
                one.put("state", 2);
                rewardsDelta.put(rid, one);
            }
            if (rewardsDelta.isEmpty()) {
                JSONObject out = errorOf("没有可领取的六星节点奖励");
                out.put("items", items);
                return out;
            }
            userDao.setUserData(uid, userData);
            JSONObject rewardsDeltaWrap = rewardsDelta;
            JSONObject groupDelta = new JSONObject(true);
            groupDelta.put("rewards", rewardsDeltaWrap);
            JSONObject groupsDelta = new JSONObject(true);
            groupsDelta.put(groupFinal, groupDelta);
            JSONObject sixDelta = new JSONObject(true);
            sixDelta.put("groups", groupsDelta);
            JSONObject dungeonDelta = new JSONObject(true);
            dungeonDelta.put("sixStar", sixDelta);
            JSONObject modified = modifiedOf("dungeon", dungeonDelta);
            appendIfChanged(modified, userData, statusBefore, invBefore);
            JSONObject out = okResponse(modified);
            out.put("items", items);
            return out;
        }
    }

    // -------------------------------------------------------- quest/hidden-stages

    @PostMapping(value = {"/quest/unlockHideStage"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject unlockHideStage(@RequestHeader(value = "secret", required = false) String secret,
                                      @RequestBody(required = false) JSONObject body,
                                      HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /quest/unlockHideStage");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        String stageId = body == null ? null : body.getString("stageId");
        if (stageId == null || stageId.isEmpty()) {
            stageId = body == null ? null : body.getString("hideStageId");
        }
        if (stageId == null || stageId.isEmpty()) {
            return errorOf("stageId 不能为空");
        }
        JSONObject at = activityTable();
        JSONArray hidden = at == null ? null : at.getJSONArray("hiddenStageData");
        String matched = null;
        if (hidden != null) {
            for (int i = 0; i < hidden.size(); i++) {
                JSONObject h = hidden.getJSONObject(i);
                if (h == null) {
                    continue;
                }
                if (stageId.equals(h.getString("stageId")) || stageId.equals(h.getString("showStageId"))) {
                    matched = h.getString("showStageId");
                    break;
                }
            }
        }
        final String stageFinal = matched != null ? matched : stageId;
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject dungeon = ensureObject(userData, "dungeon");
            JSONObject hideStages = ensureObject(dungeon, "hideStages");
            JSONObject entry = ensureObject(hideStages, stageFinal);
            if (!entry.containsKey("missions")) {
                entry.put("missions", new JSONArray());
            }
            entry.put("unlock", 1);
            userDao.setUserData(uid, userData);
            JSONObject entryDelta = new JSONObject(true);
            entryDelta.put("unlock", 1);
            JSONObject hsDelta = new JSONObject(true);
            hsDelta.put(stageFinal, entryDelta);
            JSONObject dungeonDelta = new JSONObject(true);
            dungeonDelta.put("hideStages", hsDelta);
            return okResponse(modifiedOf("dungeon", dungeonDelta));
        }
    }

    @PostMapping(value = {"/quest/getCowLevelReward"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject getCowLevelReward(@RequestHeader(value = "secret", required = false) String secret,
                                        @RequestBody(required = false) JSONObject body,
                                        HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /quest/getCowLevelReward");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        String stageId = body == null ? null : body.getString("stageId");
        if (stageId == null || stageId.isEmpty()) {
            stageId = body == null ? null : body.getString("id");
        }
        if (stageId == null || stageId.isEmpty()) {
            return errorOf("stageId 不能为空");
        }
        final String stageFinal = stageId;
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject dungeon = ensureObject(userData, "dungeon");
            JSONObject cow = ensureObject(dungeon, "cowLevel");
            long now = System.currentTimeMillis() / 1000L;
            JSONObject entry = cow.getJSONObject(stageFinal);
            if (entry == null) {
                entry = new JSONObject(true);
                entry.put("id", stageFinal);
                entry.put("fts", now);
                entry.put("rts", 0);
                cow.put(stageFinal, entry);
            }
            if (entry.getLongValue("rts") > 0) {
                // idempotente: ya reclamado
                return okResponse(new JSONObject(true));
            }
            entry.put("rts", now);
            userDao.setUserData(uid, userData);
            JSONObject entryDelta = new JSONObject(true);
            entryDelta.put("rts", now);
            JSONObject cowDelta = new JSONObject(true);
            cowDelta.put(stageFinal, entryDelta);
            JSONObject dungeonDelta = new JSONObject(true);
            dungeonDelta.put("cowLevel", cowDelta);
            // Los datos CN del server no traen tabla de recompensa por stageId: solo se marca rts.
            return okResponse(modifiedOf("dungeon", dungeonDelta));
        }
    }

    @PostMapping(value = {"/quest/getMainlineCache"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject getMainlineCache(@RequestHeader(value = "secret", required = false) String secret,
                                       @RequestBody(required = false) JSONObject body,
                                       HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /quest/getMainlineCache");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject mainline = ensureObject(userData, "mainline");
            JSONArray cache = mainline.getJSONArray("cache");
            if (cache == null || cache.isEmpty()) {
                return okResponse(new JSONObject(true));
            }
            JSONObject statusBefore = statusSnap(userData);
            JSONObject invBefore = invSnap(userData);
            for (int i = 0; i < cache.size(); i++) {
                JSONObject it = cache.getJSONObject(i);
                if (it == null) {
                    continue;
                }
                grantItem(userData, uid, it.getString("id"), it.getString("type"), it.getIntValue("count"));
            }
            mainline.put("cache", new JSONArray());
            userDao.setUserData(uid, userData);
            JSONObject mainlineDelta = new JSONObject(true);
            mainlineDelta.put("cache", new JSONArray());
            JSONObject modified = modifiedOf("mainline", mainlineDelta);
            appendIfChanged(modified, userData, statusBefore, invBefore);
            return okResponse(modified);
        }
    }

    // -------------------------------------------------------------------- depot

    @PostMapping(value = {"/depot/useFullPotentialItem"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject useFullPotentialItem(@RequestHeader(value = "secret", required = false) String secret,
                                           @RequestBody(required = false) JSONObject body,
                                           HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /depot/useFullPotentialItem");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        String itemId = body == null ? null : body.getString("itemId");
        if (itemId == null || itemId.isEmpty()) {
            return errorOf("itemId 不能为空");
        }
        JSONObject it = itemTable();
        JSONObject fullPotential = it == null ? null : it.getJSONObject("fullPotentialCharacters");
        if (fullPotential == null) {
            return errorOf("fullPotentialCharacters 表缺失");
        }
        String charId = null;
        for (String cid : fullPotential.keySet()) {
            JSONObject v = fullPotential.getJSONObject(cid);
            if (v != null && itemId.equals(v.getString("itemId"))) {
                charId = cid;
                break;
            }
        }
        if (charId == null) {
            return errorOf("未知的满潜凭证 itemId: " + itemId);
        }
        final String charFinal = charId;
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject inventory = ensureObject(userData, "inventory");
            int have = inventory.getIntValue(itemId);
            if (have <= 0) {
                return errorOf("库存中没有该凭证: " + itemId);
            }
            JSONObject troop = ensureObject(userData, "troop");
            JSONObject chars = ensureObject(troop, "chars");
            String instId = null;
            JSONObject target = null;
            for (String inst : chars.keySet()) {
                JSONObject c = chars.getJSONObject(inst);
                if (c != null && charFinal.equals(c.getString("charId"))) {
                    if (target == null || c.getIntValue("potentialRank") < target.getIntValue("potentialRank")) {
                        target = c;
                        instId = inst;
                    }
                }
            }
            if (target == null) {
                return errorOf("未拥有该干员: " + charFinal);
            }
            if (target.getIntValue("potentialRank") >= 5) {
                return errorOf("该干员已达到满潜");
            }
            int newRank = 5;
            target.put("potentialRank", newRank);
            inventory.put(itemId, have - 1);
            userDao.setUserData(uid, userData);
            JSONObject charDelta = new JSONObject(true);
            charDelta.put("potentialRank", newRank);
            JSONObject charsDelta = new JSONObject(true);
            charsDelta.put(instId, charDelta);
            JSONObject troopDelta = new JSONObject(true);
            troopDelta.put("chars", charsDelta);
            JSONObject invDelta = new JSONObject(true);
            invDelta.put(itemId, have - 1);
            JSONObject modified = new JSONObject(true);
            modified.put("troop", troopDelta);
            modified.put("inventory", invDelta);
            return okResponse(modified);
        }
    }

    // ------------------------------------------------------------------- gallery

    @PostMapping(value = {"/gallery/getThumbnailUrl"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject getThumbnailUrl(@RequestHeader(value = "secret", required = false) String secret,
                                      @RequestBody(required = false) JSONObject body,
                                      HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /gallery/getThumbnailUrl");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        JSONArray idList = body == null ? null : body.getJSONArray("idList");
        JSONArray url = new JSONArray();
        if (idList != null) {
            // El servidor no aloja los thumbnails base64 de saveDiyMagazineV1: se devuelve "" por id.
            for (int i = 0; i < idList.size(); i++) {
                url.add("");
            }
        }
        JSONObject out = okResponse(new JSONObject(true));
        out.put("url", url);
        return out;
    }

    // --------------------------------------------------------- activity genérica

    private static JSONObject activityEntry(String activityId) {
        JSONObject at = activityTable();
        JSONObject activity = at == null ? null : at.getJSONObject("activity");
        if (activity == null || activityId == null) {
            return null;
        }
        for (String type : activity.keySet()) {
            JSONObject typeMap = activity.getJSONObject(type);
            if (typeMap != null && typeMap.getJSONObject(activityId) != null) {
                JSONObject res = new JSONObject(true);
                res.put("type", type);
                res.put("data", typeMap.getJSONObject(activityId));
                return res;
            }
        }
        return null;
    }

    private static JSONObject findGood(JSONObject shop, String goodId) {
        JSONObject groups = shop == null ? null : shop.getJSONObject("shopGroup");
        if (groups == null || goodId == null) {
            return null;
        }
        for (String gid : groups.keySet()) {
            JSONObject g = groups.getJSONObject(gid);
            JSONObject goods = g == null ? null : g.getJSONObject("shopGood");
            if (goods != null && goods.containsKey(goodId)) {
                return goods.getJSONObject(goodId);
            }
        }
        return null;
    }

    private static int purchasedCount(JSONObject tshopNode, String goodId) {
        JSONArray info = tshopNode == null ? null : tshopNode.getJSONArray("info");
        int n = 0;
        if (info != null) {
            for (int i = 0; i < info.size(); i++) {
                JSONObject e = info.getJSONObject(i);
                if (e != null && goodId.equals(e.getString("id"))) {
                    n += e.getIntValue("count");
                }
            }
        }
        return n;
    }

    private static void bumpPurchased(JSONObject tshopNode, String goodId, int count) {
        JSONArray info = tshopNode.getJSONArray("info");
        if (info == null) {
            info = new JSONArray();
            tshopNode.put("info", info);
        }
        for (int i = 0; i < info.size(); i++) {
            JSONObject e = info.getJSONObject(i);
            if (e != null && goodId.equals(e.getString("id"))) {
                e.put("count", e.getIntValue("count") + count);
                return;
            }
        }
        JSONObject e = new JSONObject(true);
        e.put("id", goodId);
        e.put("count", count);
        info.add(e);
    }

    @PostMapping(value = {"/activity/getActivityShopInfo"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject getActivityShopInfo(@RequestHeader(value = "secret", required = false) String secret,
                                          @RequestBody(required = false) JSONObject body,
                                          HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/getActivityShopInfo");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        String activityId = body == null ? null : body.getString("activityId");
        if (activityId == null || activityId.isEmpty()) {
            return errorOf("activityId 不能为空");
        }
        JSONObject at = activityTable();
        JSONObject basic = at == null ? null : at.getJSONObject("basicInfo");
        JSONObject b = basic == null ? null : basic.getJSONObject(activityId);
        String shopId = b == null ? null : b.getString("templateShopId");
        if (shopId == null || shopId.isEmpty()) {
            return errorOf("活动没有 templateShopId: " + activityId);
        }
        JSONObject shop = shopTable() == null ? null : shopTable().getJSONObject(shopId);
        if (shop == null) {
            return errorOf("没有这个商店: " + shopId);
        }
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject tshop = ensureObject(userData, "tshop");
            JSONObject node = ensureObject(tshop, shopId);
            JSONArray shopList = new JSONArray();
            JSONObject groups = shop.getJSONObject("shopGroup");
            if (groups != null) {
                for (String gid : groups.keySet()) {
                    JSONObject g = groups.getJSONObject(gid);
                    JSONObject goods = g == null ? null : g.getJSONObject("shopGood");
                    if (goods == null) {
                        continue;
                    }
                    for (String goodId : goods.keySet()) {
                        JSONObject good = goods.getJSONObject(goodId);
                        if (good == null) {
                            continue;
                        }
                        JSONObject item = good.getJSONObject("item");
                        if (item == null) {
                            continue;
                        }
                        int avail = good.getIntValue("availCount");
                        int left = avail < 0 ? -1 : Math.max(0, avail - purchasedCount(node, goodId));
                        JSONObject e = new JSONObject(true);
                        e.put("goodId", goodId);
                        e.put("slotId", good.getIntValue("sortId"));
                        e.put("price", good.getIntValue("price"));
                        e.put("availCount", left);
                        e.put("overrideName", good.getString("displayName"));
                        e.put("item", item);
                        shopList.add(e);
                    }
                }
            }
            JSONObject out = okResponse(new JSONObject(true));
            out.put("shopList", shopList);
            return out;
        }
    }

    @PostMapping(value = {"/activity/exchangeActivityShopItem"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject exchangeActivityShopItem(@RequestHeader(value = "secret", required = false) String secret,
                                               @RequestBody(required = false) JSONObject body,
                                               HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/exchangeActivityShopItem");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        String activityId = body == null ? null : body.getString("activityId");
        String goodId = body == null ? null : body.getString("goodId");
        int count = body == null ? 1 : body.getIntValue("count");
        if (activityId == null || activityId.isEmpty() || goodId == null || goodId.isEmpty()) {
            return errorOf("activityId/goodId 不能为空");
        }
        if (count <= 0) {
            return errorOf("非法购买数量: " + count);
        }
        JSONObject at = activityTable();
        JSONObject basic = at == null ? null : at.getJSONObject("basicInfo");
        JSONObject b = basic == null ? null : basic.getJSONObject(activityId);
        String shopId = b == null ? null : b.getString("templateShopId");
        JSONObject shop = shopId == null || shopTable() == null ? null : shopTable().getJSONObject(shopId);
        if (shop == null) {
            return errorOf("没有这个商店: " + activityId);
        }
        JSONObject good = findGood(shop, goodId);
        if (good == null) {
            return errorOf("商店里没有这件商品: " + goodId);
        }
        if ("PROGRESS".equals(good.getString("goodType"))) {
            return errorOf("进度奖励不能直接购买: " + goodId);
        }
        JSONObject item = good.getJSONObject("item");
        if (item == null) {
            return errorOf("商品没有配置物品: " + goodId);
        }
        JSONObject priceObj = shop.getJSONObject("price");
        String currencyId = priceObj == null ? null : priceObj.getString("id");
        String currencyType = priceObj == null ? null : priceObj.getString("type");
        int unitPrice = good.getIntValue("price");
        long totalL = (long) unitPrice * count;
        if (totalL < 0 || totalL > Integer.MAX_VALUE) {
            return errorOf("总价溢出");
        }
        int totalCost = (int) totalL;
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject tshop = ensureObject(userData, "tshop");
            JSONObject node = ensureObject(tshop, shopId);
            int avail = good.getIntValue("availCount");
            if (avail >= 0 && purchasedCount(node, goodId) + count > avail) {
                return errorOf("超出限购数量: " + goodId);
            }
            JSONObject entry = activityEntry(activityId);
            String actType = entry == null ? null : entry.getString("type");
            JSONObject actState = null;
            if (actType != null) {
                JSONObject activityRoot = ensureObject(userData, "activity");
                JSONObject typeMap = ensureObject(activityRoot, actType);
                actState = ensureObject(typeMap, activityId);
            }
            // 扣款: actividad con coin si existe; si no, inventory[currencyId]
            if (actState != null && actState.containsKey("coin")) {
                int coin = actState.getIntValue("coin");
                if (coin < totalCost) {
                    return errorOf("代币不足：需要 " + totalCost + "，当前 " + coin);
                }
                actState.put("coin", coin - totalCost);
                node.put("coin", coin - totalCost);
            } else if (currencyId != null) {
                JSONObject inventory = ensureObject(userData, "inventory");
                int have = inventory.getIntValue(currencyId);
                if (have < totalCost) {
                    return errorOf("货币不足：需要 " + totalCost + "，当前 " + have);
                }
                inventory.put(currencyId, have - totalCost);
                node.put("coin", have - totalCost);
            }
            JSONObject statusBefore = statusSnap(userData);
            JSONObject invBefore = invSnap(userData);
            JSONObject grant = grantItem(userData, uid, item.getString("id"),
                    item.getString("type"), item.getIntValue("count") * count);
            bumpPurchased(node, goodId, count);
            if (node.getJSONObject("progressInfo") == null) {
                node.put("progressInfo", new JSONObject(true));
            }
            userDao.setUserData(uid, userData);
            JSONObject tshopDelta = new JSONObject(true);
            tshopDelta.put(shopId, node);
            JSONObject modified = new JSONObject(true);
            modified.put("tshop", tshopDelta);
            if (actType != null) {
                JSONObject actDelta = new JSONObject(true);
                actDelta.put(activityId, actState);
                JSONObject activityDelta = new JSONObject(true);
                activityDelta.put(actType, actDelta);
                modified.put("activity", activityDelta);
            }
            appendIfChanged(modified, userData, statusBefore, invBefore);
            JSONObject out = okResponse(modified);
            out.put("itemList", new JSONArray(java.util.Collections.singletonList(grant)));
            return out;
        }
    }

    @PostMapping(value = {"/activity/getActivityCollectionReward"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject getActivityCollectionReward(@RequestHeader(value = "secret", required = false) String secret,
                                                  @RequestBody(required = false) JSONObject body,
                                                  HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/getActivityCollectionReward");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        String activityId = body == null ? null : body.getString("activityId");
        int index = body == null ? 0 : body.getIntValue("index");
        JSONObject entry = activityEntry(activityId);
        if (entry == null || !"COLLECTION".equals(entry.getString("type"))) {
            return errorOf("不是 COLLECTION 活动: " + activityId);
        }
        JSONArray collections = entry.getJSONObject("data").getJSONArray("collections");
        JSONObject col = null;
        if (collections != null) {
            for (int i = 0; i < collections.size(); i++) {
                JSONObject c = collections.getJSONObject(i);
                if (c != null && c.getIntValue("id") == index) {
                    col = c;
                    break;
                }
            }
        }
        if (col == null) {
            return errorOf("未知的收集奖励 index: " + index);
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
            JSONObject activityRoot = ensureObject(userData, "activity");
            JSONObject collectionMap = ensureObject(activityRoot, "COLLECTION");
            JSONObject state = ensureObject(collectionMap, actFinal);
            JSONObject point = ensureObject(state, "point");
            JSONObject history = ensureObject(state, "history");
            String key = String.valueOf(idxFinal);
            if (history.containsKey(key)) {
                return okResponse(new JSONObject(true));
            }
            String pointId = col.getString("pointId");
            int need = col.getIntValue("pointCnt");
            if (point.getIntValue(pointId) < need) {
                return okResponse(new JSONObject(true));
            }
            JSONArray rewards = new JSONArray();
            JSONObject stat = new JSONObject(true);
            stat.put("ts", String.valueOf(System.currentTimeMillis() / 1000L));
            history.put(key, stat);
            JSONObject statusBefore = statusSnap(userData);
            JSONObject invBefore = invSnap(userData);
            JSONObject grant = grantItem(userData, uid, col.getString("itemId"),
                    col.getString("itemType"), col.getIntValue("itemCnt"));
            rewards.add(grant);
            userDao.setUserData(uid, userData);
            JSONObject historyDelta = new JSONObject(true);
            historyDelta.put(key, stat);
            JSONObject stateDelta = new JSONObject(true);
            stateDelta.put("history", historyDelta);
            JSONObject collDelta = new JSONObject(true);
            collDelta.put(actFinal, stateDelta);
            JSONObject activityDelta = new JSONObject(true);
            activityDelta.put("COLLECTION", collDelta);
            JSONObject modified = modifiedOf("activity", activityDelta);
            appendIfChanged(modified, userData, statusBefore, invBefore);
            JSONObject out = okResponse(modified);
            out.put("rewards", rewards);
            return out;
        }
    }

    private static JSONArray rewardsOfMilestone(JSONObject t) {
        JSONArray out = new JSONArray();
        if (t == null) {
            return out;
        }
        String[] keys = {"rewardList", "rewards", "rewardItem", "normalItem", "item"};
        for (String k : keys) {
            Object v = t.get(k);
            if (v instanceof JSONArray) {
                JSONArray a = (JSONArray) v;
                for (int i = 0; i < a.size(); i++) {
                    JSONObject o = a.getJSONObject(i);
                    if (o != null) {
                        out.add(o);
                    }
                }
                if (!out.isEmpty()) {
                    return out;
                }
            } else if (v instanceof JSONObject) {
                out.add((JSONObject) v);
                return out;
            }
        }
        return out;
    }

    private static int needOfMilestone(JSONObject t) {
        if (t == null) {
            return 0;
        }
        String[] keys = {"needPointCnt", "needPoint", "point", "tokenNum", "nodePoint"};
        for (String k : keys) {
            if (t.containsKey(k) && t.getIntValue(k) > 0) {
                return t.getIntValue(k);
            }
        }
        return 0;
    }

    private static JSONObject findStateByActivityId(JSONObject userData, String activityId) {
        JSONObject activityRoot = userData.getJSONObject("activity");
        if (activityRoot == null) {
            return null;
        }
        for (String type : activityRoot.keySet()) {
            JSONObject typeMap = activityRoot.getJSONObject(type);
            if (typeMap == null) {
                continue;
            }
            JSONObject st = typeMap.getJSONObject(activityId);
            if (st != null) {
                return st;
            }
        }
        return null;
    }

    private JSONObject rewardMilestoneCommon(String secret, JSONObject body,
            HttpServletRequest request, HttpServletResponse response, boolean all) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request)
                + "] /activity/" + (all ? "rewardAllMilestone" : "rewardMilestone"));
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        String activityId = body == null ? null : body.getString("activityId");
        String milestoneId = body == null ? null : body.getString("milestoneId");
        if (activityId == null || activityId.isEmpty() || (!all && (milestoneId == null || milestoneId.isEmpty()))) {
            return errorOf("activityId/milestoneId 不能为空");
        }
        JSONObject entry = activityEntry(activityId);
        if (entry == null) {
            return errorOf("未知的活动: " + activityId);
        }
        String type = entry.getString("type");
        JSONObject data = entry.getJSONObject("data");
        JSONArray list = null;
        for (String k : new String[]{"milestoneList", "mileStoneList", "milestoneData", "mileStoneInfoList"}) {
            if (data.getJSONArray(k) != null) {
                list = data.getJSONArray(k);
                break;
            }
        }
        if (list == null) {
            return errorOf("活动没有 milestone 列表: " + activityId);
        }
        final String actFinal = activityId;
        final String typeFinal = type;
        final JSONArray tableList = list;
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject activityRoot = ensureObject(userData, "activity");
            JSONObject typeMap = ensureObject(activityRoot, typeFinal);
            JSONObject state = ensureObject(typeMap, actFinal);
            JSONObject milestone = ensureObject(state, "milestone");
            JSONArray got = milestone.getJSONArray("got");
            if (got == null) {
                got = new JSONArray();
                milestone.put("got", got);
            }
            int point = milestone.getIntValue("point");
            JSONObject statusBefore = statusSnap(userData);
            JSONObject invBefore = invSnap(userData);
            JSONArray items = new JSONArray();
            JSONArray gotDelta = new JSONArray();
            for (int i = 0; i < tableList.size(); i++) {
                JSONObject t = tableList.getJSONObject(i);
                if (t == null) {
                    continue;
                }
                String id = t.getString("id");
                if (id == null) {
                    id = t.getString("milestoneId");
                }
                if (id == null) {
                    id = t.getString("mileStoneId");
                }
                if (id == null) {
                    continue;
                }
                if (!all && !id.equals(milestoneId)) {
                    continue;
                }
                if (got.contains(id)) {
                    continue;
                }
                int need = needOfMilestone(t);
                if (need > 0 && point < need) {
                    continue;
                }
                JSONArray rws = rewardsOfMilestone(t);
                for (int k = 0; k < rws.size(); k++) {
                    JSONObject rw = rws.getJSONObject(k);
                    if (rw == null) {
                        continue;
                    }
                    JSONObject grant = grantItem(userData, uid, rw.getString("id"),
                            rw.getString("type"), rw.getIntValue("count"));
                    items.add(grant);
                }
                got.add(id);
                gotDelta.add(id);
            }
            if (gotDelta.isEmpty()) {
                JSONObject out = okResponse(new JSONObject(true));
                out.put("items", items);
                return out;
            }
            userDao.setUserData(uid, userData);
            JSONObject milDelta = new JSONObject(true);
            milDelta.put("got", gotDelta);
            JSONObject stDelta = new JSONObject(true);
            stDelta.put("milestone", milDelta);
            JSONObject typeDelta = new JSONObject(true);
            typeDelta.put(actFinal, stDelta);
            JSONObject activityDelta = new JSONObject(true);
            activityDelta.put(typeFinal, typeDelta);
            JSONObject modified = modifiedOf("activity", activityDelta);
            appendIfChanged(modified, userData, statusBefore, invBefore);
            JSONObject out = okResponse(modified);
            out.put("items", items);
            return out;
        }
    }

    @PostMapping(value = {"/activity/rewardMilestone"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject rewardMilestone(@RequestHeader(value = "secret", required = false) String secret,
                                      @RequestBody(required = false) JSONObject body,
                                      HttpServletRequest request, HttpServletResponse response) {
        return rewardMilestoneCommon(secret, body, request, response, false);
    }

    @PostMapping(value = {"/activity/rewardAllMilestone"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject rewardAllMilestone(@RequestHeader(value = "secret", required = false) String secret,
                                         @RequestBody(required = false) JSONObject body,
                                         HttpServletRequest request, HttpServletResponse response) {
        return rewardMilestoneCommon(secret, body, request, response, true);
    }

    // ------------------------------------------------------ activity Act5D0/9D0

    @PostMapping(value = {"/activity/typeAct5d0/getReward"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject act5d0GetReward(@RequestHeader(value = "secret", required = false) String secret,
                                      @RequestBody(required = false) JSONObject body,
                                      HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/typeAct5d0/getReward");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        String activityId = body == null ? null : body.getString("activityId");
        String rewardId = body == null ? null : body.getString("rewardId");
        if (activityId == null || activityId.isEmpty() || rewardId == null || rewardId.isEmpty()) {
            return errorOf("activityId/rewardId 不能为空");
        }
        JSONObject entry = activityEntry(activityId);
        if (entry == null || !"TYPE_ACT5D0".equals(entry.getString("type"))) {
            return errorOf("不是 TYPE_ACT5D0 活动: " + activityId);
        }
        JSONArray list = entry.getJSONObject("data").getJSONArray("mileStoneInfo");
        JSONObject target = null;
        if (list != null) {
            for (int i = 0; i < list.size(); i++) {
                JSONObject t = list.getJSONObject(i);
                if (t != null && (rewardId.equals(t.getString("mileStoneId")) || rewardId.equals(t.getString("id")))) {
                    target = t;
                    break;
                }
            }
        }
        if (target == null) {
            return errorOf("未知的 mileStoneId: " + rewardId);
        }
        final String actFinal = activityId;
        final String ridFinal = rewardId;
        final JSONObject targetFinal = target;
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject activityRoot = ensureObject(userData, "activity");
            JSONObject typeMap = ensureObject(activityRoot, "TYPE_ACT5D0");
            JSONObject state = ensureObject(typeMap, actFinal);
            JSONObject pointReward = ensureObject(state, "point_reward");
            JSONObject got = ensureObject(pointReward, "got");
            if (got.containsKey(ridFinal)) {
                return okResponse(new JSONObject(true));
            }
            JSONObject rewards = targetFinal.getJSONObject("normalItem");
            JSONObject grant = null;
            if (rewards != null) {
                grant = grantItem(userData, uid, rewards.getString("id"),
                        rewards.getString("type"), rewards.getIntValue("count"));
            }
            got.put(ridFinal, 1);
            userDao.setUserData(uid, userData);
            JSONObject gotDelta = new JSONObject(true);
            gotDelta.put(ridFinal, 1);
            JSONObject prDelta = new JSONObject(true);
            prDelta.put("got", gotDelta);
            JSONObject stDelta = new JSONObject(true);
            stDelta.put("point_reward", prDelta);
            JSONObject typeDelta = new JSONObject(true);
            typeDelta.put(actFinal, stDelta);
            JSONObject activityDelta = new JSONObject(true);
            activityDelta.put("TYPE_ACT5D0", typeDelta);
            JSONObject out = okResponse(modifiedOf("activity", activityDelta));
            JSONArray rewardArr = new JSONArray();
            if (grant != null) {
                rewardArr.add(grant);
            }
            out.put("reward", rewardArr);
            return out;
        }
    }

    @PostMapping(value = {"/activity/typeAct9d0/readNews"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject act9d0ReadNews(@RequestHeader(value = "secret", required = false) String secret,
                                     @RequestBody(required = false) JSONObject body,
                                     HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/typeAct9d0/readNews");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        String activityId = body == null ? null : body.getString("activityId");
        JSONArray newsIds = body == null ? null : body.getJSONArray("newsIds");
        if (activityId == null || activityId.isEmpty() || newsIds == null) {
            return errorOf("activityId/newsIds 不能为空");
        }
        JSONObject entry = activityEntry(activityId);
        if (entry == null || !"TYPE_ACT9D0".equals(entry.getString("type"))) {
            return errorOf("不是 TYPE_ACT9D0 活动: " + activityId);
        }
        final String actFinal = activityId;
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject activityRoot = ensureObject(userData, "activity");
            JSONObject typeMap = ensureObject(activityRoot, "TYPE_ACT9D0");
            JSONObject state = ensureObject(typeMap, actFinal);
            JSONObject news = ensureObject(state, "news");
            JSONObject newsDelta = new JSONObject(true);
            for (int i = 0; i < newsIds.size(); i++) {
                String nid = newsIds.getString(i);
                if (nid != null && !news.containsKey(nid)) {
                    news.put(nid, 1);
                    newsDelta.put(nid, 1);
                }
            }
            if (newsDelta.isEmpty()) {
                return okResponse(new JSONObject(true));
            }
            userDao.setUserData(uid, userData);
            JSONObject stDelta = new JSONObject(true);
            stDelta.put("news", newsDelta);
            JSONObject actDelta = new JSONObject(true);
            actDelta.put(actFinal, stDelta);
            JSONObject activityDelta = new JSONObject(true);
            activityDelta.put("TYPE_ACT9D0", actDelta);
            return okResponse(modifiedOf("activity", activityDelta));
        }
    }

    @PostMapping(value = {"/activity/year5General/getInfReward"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject year5InfReward(@RequestHeader(value = "secret", required = false) String secret,
                                     @RequestBody(required = false) JSONObject body,
                                     HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/year5General/getInfReward");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        String activityId = body == null ? null : body.getString("activityId");
        int rewardCount = body == null ? 1 : body.getIntValue("rewardCount");
        if (activityId == null || activityId.isEmpty() || rewardCount <= 0) {
            return errorOf("activityId/rewardCount 无效");
        }
        JSONObject entry = activityEntry(activityId);
        if (entry == null || !"YEAR_5_GENERAL".equals(entry.getString("type"))) {
            return errorOf("不是 YEAR_5_GENERAL 活动: " + activityId);
        }
        JSONArray rewards = entry.getJSONObject("data").getJSONArray("unlimitedApRewards");
        if (rewards == null) {
            return errorOf("活动没有 unlimitedApRewards: " + activityId);
        }
        final String actFinal = activityId;
        final int want = rewardCount;
        final JSONArray table = rewards;
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject activityRoot = ensureObject(userData, "activity");
            JSONObject typeMap = ensureObject(activityRoot, "YEAR_5_GENERAL");
            JSONObject state = ensureObject(typeMap, actFinal);
            int next = state.getIntValue("nextRewardIndex");
            JSONObject statusBefore = statusSnap(userData);
            JSONObject invBefore = invSnap(userData);
            JSONArray rewardOut = new JSONArray();
            int granted = 0;
            for (int n = 0; n < want; n++) {
                if (next >= table.size()) {
                    break;
                }
                JSONObject def = table.getJSONObject(next);
                JSONObject item = def == null ? null : def.getJSONObject("rewardItem");
                if (item == null) {
                    break;
                }
                JSONObject grant = grantItem(userData, uid, item.getString("id"),
                        item.getString("type"), item.getIntValue("count"));
                rewardOut.add(grant);
                next++;
                granted++;
            }
            if (granted == 0) {
                JSONObject out = okResponse(new JSONObject(true));
                out.put("reward", rewardOut);
                return out;
            }
            state.put("nextRewardIndex", next);
            userDao.setUserData(uid, userData);
            JSONObject stDelta = new JSONObject(true);
            stDelta.put("nextRewardIndex", next);
            JSONObject actDelta = new JSONObject(true);
            actDelta.put(actFinal, stDelta);
            JSONObject activityDelta = new JSONObject(true);
            activityDelta.put("YEAR_5_GENERAL", actDelta);
            JSONObject modified = modifiedOf("activity", activityDelta);
            appendIfChanged(modified, userData, statusBefore, invBefore);
            JSONObject out = okResponse(modified);
            out.put("reward", rewardOut);
            return out;
        }
    }

    // ---------------------------------------------------------- charm act12side

    private JSONObject art12State(JSONObject userData, String activityId) {
        JSONObject activityRoot = ensureObject(userData, "activity");
        JSONObject typeMap = ensureObject(activityRoot, "TYPE_ACT12SIDE");
        JSONObject state = ensureObject(typeMap, activityId);
        if (!state.containsKey("coin")) {
            state.put("coin", 0);
        }
        if (!state.containsKey("campaignCnt")) {
            state.put("campaignCnt", 0);
        }
        if (!state.containsKey("favorList")) {
            state.put("favorList", new JSONArray());
        }
        ensureObject(state, "milestone");
        ensureObject(state, "charm");
        return state;
    }

    @PostMapping(value = {"/activity/recycleCharms"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject recycleCharms(@RequestHeader(value = "secret", required = false) String secret,
                                    @RequestBody(required = false) JSONObject body,
                                    HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/recycleCharms");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        String activityId = body == null ? null : body.getString("activityId");
        JSONObject entry = activityEntry(activityId);
        if (entry == null || !"TYPE_ACT12SIDE".equals(entry.getString("type"))) {
            return errorOf("不是 TYPE_ACT12SIDE 活动: " + activityId);
        }
        final String actFinal = activityId;
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject charm = ensureObject(userData, "charm");
            JSONObject charms = ensureObject(charm, "charms");
            JSONObject settles = new JSONObject(true);
            int total = 0;
            for (String cid : charms.keySet()) {
                int cnt = charms.getIntValue(cid);
                if (cnt > 0) {
                    settles.put(cid, cnt);
                    total += cnt;
                }
            }
            if (total == 0) {
                JSONObject out = okResponse(new JSONObject(true));
                out.put("settles", settles);
                out.put("coinGot", new JSONArray());
                out.put("items", new JSONArray());
                return out;
            }
            JSONObject actState = art12State(userData, actFinal);
            JSONObject charmInfo = ensureObject(actState, "charm");
            charmInfo.put("recycleStack", charmInfo.getIntValue("recycleStack") + total);
            charm.put("charms", new JSONObject(true));
            charm.put("squad", new JSONArray());
            userDao.setUserData(uid, userData);
            JSONObject charmDelta = new JSONObject(true);
            charmDelta.put("charms", new JSONObject(true));
            charmDelta.put("squad", new JSONArray());
            JSONObject stateDelta = new JSONObject(true);
            stateDelta.put("charm", charmInfo);
            JSONObject actDelta = new JSONObject(true);
            actDelta.put(actFinal, stateDelta);
            JSONObject typeDelta = new JSONObject(true);
            typeDelta.put("TYPE_ACT12SIDE", actDelta);
            JSONObject modified = new JSONObject(true);
            modified.put("charm", charmDelta);
            modified.put("activity", typeDelta);
            JSONObject out = okResponse(modified);
            out.put("settles", settles);
            out.put("coinGot", new JSONArray());
            out.put("items", new JSONArray());
            return out;
        }
    }

    @PostMapping(value = {"/activity/tryGetCharmFirstReward"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject tryGetCharmFirstReward(@RequestHeader(value = "secret", required = false) String secret,
                                             @RequestBody(required = false) JSONObject body,
                                             HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /activity/tryGetCharmFirstReward");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        String activityId = body == null ? null : body.getString("activityId");
        JSONObject entry = activityEntry(activityId);
        if (entry == null || !"TYPE_ACT12SIDE".equals(entry.getString("type"))) {
            return errorOf("不是 TYPE_ACT12SIDE 活动: " + activityId);
        }
        JSONObject constData = entry.getJSONObject("data").getJSONObject("constData");
        String autoCharm = constData == null ? null : constData.getString("autoGetCharmId");
        if (autoCharm == null || autoCharm.isEmpty()) {
            autoCharm = "level_cost_1";
        }
        final String actFinal = activityId;
        final String charmId = autoCharm;
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject actState = art12State(userData, actFinal);
            JSONObject charmInfo = ensureObject(actState, "charm");
            JSONArray firstGot = charmInfo.getJSONArray("firstGotReward");
            if (firstGot == null) {
                firstGot = new JSONArray();
                charmInfo.put("firstGotReward", firstGot);
            }
            JSONObject settles = new JSONObject(true);
            if (firstGot.contains(charmId)) {
                JSONObject out = okResponse(new JSONObject(true));
                out.put("settles", settles);
                out.put("coinGot", new JSONArray());
                return out;
            }
            firstGot.add(charmId);
            JSONObject charm = ensureObject(userData, "charm");
            JSONObject charms = ensureObject(charm, "charms");
            charms.put(charmId, charms.getIntValue(charmId) + 1);
            settles.put(charmId, 1);
            userDao.setUserData(uid, userData);
            JSONObject put = new JSONObject(true);
            put.put(charmId, charms.getIntValue(charmId));
            JSONObject charmDelta = new JSONObject(true);
            charmDelta.put("charms", put);
            JSONObject stateDelta = new JSONObject(true);
            stateDelta.put("charm", charmInfo);
            JSONObject actDelta = new JSONObject(true);
            actDelta.put(actFinal, stateDelta);
            JSONObject typeDelta = new JSONObject(true);
            typeDelta.put("TYPE_ACT12SIDE", actDelta);
            JSONObject modified = new JSONObject(true);
            modified.put("charm", charmDelta);
            modified.put("activity", typeDelta);
            JSONObject out = okResponse(modified);
            out.put("settles", settles);
            out.put("coinGot", new JSONArray());
            return out;
        }
    }
}
