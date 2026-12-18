package com.hypergryph.arknights.game;

import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;
import com.hypergryph.arknights.ArknightsApplication;
import com.hypergryph.arknights.core.dao.userDao;
import com.hypergryph.arknights.core.pojo.Account;
import java.util.List;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

/**
 * G-09: deepSea (10), explore (8), siracusaMap (6) del cliente 38.7.61.
 */
@RestController
public class g09Compat {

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

    private static JSONObject deltaTwo(String rootKey, String childKey, Object childValue) {
        JSONObject child = new JSONObject(true);
        child.put(childKey, childValue);
        JSONObject modified = new JSONObject(true);
        modified.put(rootKey, child);
        return modified;
    }

    private static JSONObject deepSeaState(JSONObject userData) {
        JSONObject ds = ensureObject(userData, "deepSea");
        ensureObject(ds, "logs");
        ensureObject(ds, "nodes");
        ensureObject(ds, "events");
        ensureObject(ds, "places");
        ensureObject(ds, "choices");
        ensureObject(ds, "stories");
        ensureObject(ds, "techTrees");
        ensureObject(ds, "treasures");
        return ds;
    }

    // ------------------------------------------------------------------- deepSea

    @PostMapping(value = {"/deepSea/place"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject dsPlace(@RequestHeader(value = "secret", required = false) String secret,
                              @RequestBody(required = false) JSONObject body,
                              HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /deepSea/place");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        String placeId = body == null ? null : body.getString("placeId");
        if (placeId == null || placeId.isEmpty()) {
            return errorOf("placeId 不能为空");
        }
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject ds = deepSeaState(userData);
            JSONObject places = ensureObject(ds, "places");
            places.put(placeId, 1);
            userDao.setUserData(uid, userData);
            JSONObject pDelta = new JSONObject(true);
            pDelta.put(placeId, 1);
            return okResponse(deltaTwo("deepSea", "places", pDelta));
        }
    }

    @PostMapping(value = {"/deepSea/node"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject dsNode(@RequestHeader(value = "secret", required = false) String secret,
                             @RequestBody(required = false) JSONObject body,
                             HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /deepSea/node");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        String nodeId = body == null ? null : body.getString("nodeId");
        if (nodeId == null || nodeId.isEmpty()) {
            return errorOf("nodeId 不能为空");
        }
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject ds = deepSeaState(userData);
            JSONObject nodes = ensureObject(ds, "nodes");
            nodes.put(nodeId, 1);
            userDao.setUserData(uid, userData);
            JSONObject nDelta = new JSONObject(true);
            nDelta.put(nodeId, 1);
            return okResponse(deltaTwo("deepSea", "nodes", nDelta));
        }
    }

    @PostMapping(value = {"/deepSea/story"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject dsStory(@RequestHeader(value = "secret", required = false) String secret,
                              @RequestBody(required = false) JSONObject body,
                              HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /deepSea/story");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        String storyKey = body == null ? null : body.getString("storyKey");
        String nodeId = body == null ? null : body.getString("nodeId");
        if (storyKey == null || storyKey.isEmpty()) {
            storyKey = nodeId;
        }
        if (storyKey == null || storyKey.isEmpty()) {
            return errorOf("storyKey 不能为空");
        }
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject ds = deepSeaState(userData);
            JSONObject stories = ensureObject(ds, "stories");
            stories.put(storyKey, 1);
            userDao.setUserData(uid, userData);
            JSONObject sDelta = new JSONObject(true);
            sDelta.put(storyKey, 1);
            return okResponse(deltaTwo("deepSea", "stories", sDelta));
        }
    }

    @PostMapping(value = {"/deepSea/treasure"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject dsTreasure(@RequestHeader(value = "secret", required = false) String secret,
                                 @RequestBody(required = false) JSONObject body,
                                 HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /deepSea/treasure");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        String treasureId = body == null ? null : body.getString("treasureId");
        if (treasureId == null || treasureId.isEmpty()) {
            return errorOf("treasureId 不能为空");
        }
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject ds = deepSeaState(userData);
            JSONObject treasures = ensureObject(ds, "treasures");
            treasures.put(treasureId, 1);
            userDao.setUserData(uid, userData);
            JSONObject tDelta = new JSONObject(true);
            tDelta.put(treasureId, 1);
            return okResponse(deltaTwo("deepSea", "treasures", tDelta));
        }
    }

    @PostMapping(value = {"/deepSea/choice"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject dsChoice(@RequestHeader(value = "secret", required = false) String secret,
                               @RequestBody(required = false) JSONObject body,
                               HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /deepSea/choice");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        String nodeId = body == null ? null : body.getString("nodeId");
        int idx = body == null ? 0 : body.getIntValue("choiceIdx");
        if (nodeId == null || nodeId.isEmpty()) {
            return errorOf("nodeId 不能为空");
        }
        if (idx < 0) {
            return errorOf("choiceIdx 非法");
        }
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject ds = deepSeaState(userData);
            JSONObject choices = ensureObject(ds, "choices");
            JSONArray arr = choices.getJSONArray(nodeId);
            if (arr == null) {
                arr = new JSONArray();
                choices.put(nodeId, arr);
            }
            while (arr.size() <= idx) {
                arr.add(0);
            }
            arr.set(idx, 1);
            userDao.setUserData(uid, userData);
            JSONObject cDelta = new JSONObject(true);
            cDelta.put(nodeId, arr);
            return okResponse(deltaTwo("deepSea", "choices", cDelta));
        }
    }

    @PostMapping(value = {"/deepSea/event"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject dsEvent(@RequestHeader(value = "secret", required = false) String secret,
                              @RequestBody(required = false) JSONObject body,
                              HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /deepSea/event");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        String eventId = body == null ? null : body.getString("eventId");
        if (eventId == null || eventId.isEmpty()) {
            return errorOf("eventId 不能为空");
        }
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject ds = deepSeaState(userData);
            JSONObject events = ensureObject(ds, "events");
            events.put(eventId, 1);
            userDao.setUserData(uid, userData);
            JSONObject eDelta = new JSONObject(true);
            eDelta.put(eventId, 1);
            return okResponse(deltaTwo("deepSea", "events", eDelta));
        }
    }

    @PostMapping(value = {"/deepSea/techTreeUnlock"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject dsTechUnlock(@RequestHeader(value = "secret", required = false) String secret,
                                   @RequestBody(required = false) JSONObject body,
                                   HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /deepSea/techTreeUnlock");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        String techTreeId = body == null ? null : body.getString("techTreeId");
        if (techTreeId == null || techTreeId.isEmpty()) {
            return errorOf("techTreeId 不能为空");
        }
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject ds = deepSeaState(userData);
            JSONObject tech = ensureObject(ds, "techTrees");
            JSONObject entry = tech.getJSONObject(techTreeId);
            if (entry == null) {
                entry = new JSONObject(true);
                entry.put("branch", "");
                tech.put(techTreeId, entry);
            }
            entry.put("state", 1);
            userDao.setUserData(uid, userData);
            JSONObject entryDelta = new JSONObject(true);
            entryDelta.put(techTreeId, entry);
            return okResponse(deltaTwo("deepSea", "techTrees", entryDelta));
        }
    }

    @PostMapping(value = {"/deepSea/techTreeActive"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject dsTechActive(@RequestHeader(value = "secret", required = false) String secret,
                                   @RequestBody(required = false) JSONObject body,
                                   HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /deepSea/techTreeActive");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        String techTreeId = body == null ? null : body.getString("techTreeId");
        if (techTreeId == null || techTreeId.isEmpty()) {
            return errorOf("techTreeId 不能为空");
        }
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject ds = deepSeaState(userData);
            JSONObject tech = ensureObject(ds, "techTrees");
            JSONObject entry = tech.getJSONObject(techTreeId);
            if (entry == null) {
                entry = new JSONObject(true);
                entry.put("branch", "");
                tech.put(techTreeId, entry);
            }
            entry.put("state", 1);
            userDao.setUserData(uid, userData);
            JSONObject entryDelta = new JSONObject(true);
            entryDelta.put(techTreeId, entry);
            return okResponse(deltaTwo("deepSea", "techTrees", entryDelta));
        }
    }

    @PostMapping(value = {"/deepSea/branch"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject dsBranch(@RequestHeader(value = "secret", required = false) String secret,
                               @RequestBody(required = false) JSONObject body,
                               HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /deepSea/branch");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        JSONArray branches = body == null ? null : body.getJSONArray("branches");
        if (branches == null) {
            return errorOf("branches 不能为空");
        }
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject ds = deepSeaState(userData);
            JSONObject tech = ensureObject(ds, "techTrees");
            JSONObject techDelta = new JSONObject(true);
            for (int i = 0; i < branches.size(); i++) {
                JSONObject b = branches.getJSONObject(i);
                if (b == null) {
                    continue;
                }
                String id = b.getString("techTreeId");
                if (id == null || id.isEmpty()) {
                    continue;
                }
                JSONObject entry = tech.getJSONObject(id);
                if (entry == null) {
                    entry = new JSONObject(true);
                    entry.put("state", 1);
                    tech.put(id, entry);
                }
                entry.put("branch", b.getString("branchId") == null ? "" : b.getString("branchId"));
                techDelta.put(id, entry);
            }
            userDao.setUserData(uid, userData);
            return okResponse(deltaTwo("deepSea", "techTrees", techDelta));
        }
    }

    // -------------------------------------------------------------------- explore

    private static JSONObject exploreRoot(JSONObject userData) {
        JSONObject mainline = ensureObject(userData, "mainline");
        JSONObject explore = ensureObject(mainline, "explore");
        JSONObject outer = ensureObject(explore, "outer");
        ensureObject(outer, "mission");
        if (outer.getJSONArray("historyPaths") == null) {
            outer.put("historyPaths", new JSONArray());
        }
        outer.put("isOpen", outer.getBooleanValue("isOpen"));
        return explore;
    }

    private static JSONObject deltaExplore(JSONObject outerDelta, JSONObject gameDelta) {
        JSONObject exDelta = new JSONObject(true);
        exDelta.put("outer", outerDelta == null ? new JSONObject(true) : outerDelta);
        if (gameDelta != null) {
            exDelta.put("game", gameDelta);
        }
        JSONObject mainline = new JSONObject(true);
        mainline.put("explore", exDelta);
        JSONObject modified = new JSONObject(true);
        modified.put("mainline", mainline);
        return modified;
    }

    @PostMapping(value = {"/explore/confirmMission"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject exConfirmMission(@RequestHeader(value = "secret", required = false) String secret,
                                       @RequestBody(required = false) JSONObject body,
                                       HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /explore/confirmMission");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        String id = body == null ? null : body.getString("id");
        if (id == null || id.isEmpty()) {
            return errorOf("id 不能为空");
        }
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject explore = exploreRoot(userData);
            JSONObject outer = explore.getJSONObject("outer");
            JSONObject missions = ensureObject(outer, "mission");
            JSONObject m = ensureObject(missions, id);
            m.put("state", 2);
            userDao.setUserData(uid, userData);
            JSONObject mDelta = new JSONObject(true);
            mDelta.put(id, m);
            JSONObject outerDelta = new JSONObject(true);
            outerDelta.put("mission", mDelta);
            return okResponse(deltaExplore(outerDelta, null));
        }
    }

    @PostMapping(value = {"/explore/confirmMissionList"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject exConfirmMissionList(@RequestHeader(value = "secret", required = false) String secret,
                                           @RequestBody(required = false) JSONObject body,
                                           HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /explore/confirmMissionList");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        JSONArray ids = body == null ? null : body.getJSONArray("idList");
        if (ids == null) {
            return errorOf("idList 不能为空");
        }
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject explore = exploreRoot(userData);
            JSONObject outer = explore.getJSONObject("outer");
            JSONObject missions = ensureObject(outer, "mission");
            JSONObject mDelta = new JSONObject(true);
            for (int i = 0; i < ids.size(); i++) {
                String id = ids.getString(i);
                if (id == null || id.isEmpty()) {
                    continue;
                }
                JSONObject m = ensureObject(missions, id);
                m.put("state", 2);
                mDelta.put(id, m);
            }
            userDao.setUserData(uid, userData);
            JSONObject outerDelta = new JSONObject(true);
            outerDelta.put("mission", mDelta);
            return okResponse(deltaExplore(outerDelta, null));
        }
    }

    @PostMapping(value = {"/explore/selectInitGroup"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject exSelectInitGroup(@RequestHeader(value = "secret", required = false) String secret,
                                        @RequestBody(required = false) JSONObject body,
                                        HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /explore/selectInitGroup");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        String groupId = body == null ? "" : body.getString("groupId");
        boolean heritage = body != null && body.getBooleanValue("heritage");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject explore = exploreRoot(userData);
            JSONObject outer = explore.getJSONObject("outer");
            outer.put("isOpen", true);
            JSONObject game = new JSONObject(true);
            JSONObject state = new JSONObject(true);
            state.put("abilities", new JSONObject(true));
            state.put("groupId", groupId == null ? "" : groupId);
            state.put("groupCode", heritage ? "heritage" : "");
            state.put("state", 0);
            state.put("targets", new JSONArray());
            state.put("stageId", "");
            state.put("nextStageId", "");
            state.put("stageNodeIndex", 0);
            state.put("blockStageId", "");
            state.put("broadCast", new JSONArray());
            state.put("startTs", System.currentTimeMillis() / 1000L);
            game.put("state", state);
            game.put("node", new JSONObject(true));
            game.put("map", new JSONObject(true));
            game.put("log", new JSONObject(true));
            explore.put("game", game);
            userDao.setUserData(uid, userData);
            JSONObject outerDelta = new JSONObject(true);
            outerDelta.put("isOpen", true);
            return okResponse(deltaExplore(outerDelta, game));
        }
    }

    @PostMapping(value = {"/explore/selectEventChoice"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject exSelectEventChoice(@RequestHeader(value = "secret", required = false) String secret,
                                          @RequestBody(required = false) JSONObject body,
                                          HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /explore/selectEventChoice");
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
            JSONObject explore = exploreRoot(userData);
            userDao.setUserData(uid, userData);
            JSONObject out = okResponse(deltaExplore(new JSONObject(true), null));
            out.put("success", true);
            out.put("choiceChose", "");
            return out;
        }
    }

    @PostMapping(value = {"/explore/selectTargetChoice"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject exSelectTargetChoice(@RequestHeader(value = "secret", required = false) String secret,
                                           @RequestBody(required = false) JSONObject body,
                                           HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /explore/selectTargetChoice");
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
            JSONObject explore = exploreRoot(userData);
            JSONObject game = explore.getJSONObject("game");
            if (game != null) {
                JSONObject state = ensureObject(game, "state");
                int idx = body == null ? 0 : body.getIntValue("index");
                JSONArray targets = state.getJSONArray("targets");
                if (targets == null) {
                    targets = new JSONArray();
                    state.put("targets", targets);
                }
                while (targets.size() <= idx) {
                    targets.add("");
                }
                targets.set(idx, "selected");
            }
            userDao.setUserData(uid, userData);
            return okResponse(deltaExplore(new JSONObject(true), game));
        }
    }

    @PostMapping(value = {"/explore/confirmPassTarget"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject exConfirmPassTarget(@RequestHeader(value = "secret", required = false) String secret,
                                          @RequestBody(required = false) JSONObject body,
                                          HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /explore/confirmPassTarget");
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
            JSONObject explore = exploreRoot(userData);
            JSONObject game = explore.getJSONObject("game");
            if (game != null) {
                JSONObject state = ensureObject(game, "state");
                state.put("state", 1);
            }
            userDao.setUserData(uid, userData);
            return okResponse(deltaExplore(new JSONObject(true), game));
        }
    }

    @PostMapping(value = {"/explore/settleGame"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject exSettleGame(@RequestHeader(value = "secret", required = false) String secret,
                                   @RequestBody(required = false) JSONObject body,
                                   HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /explore/settleGame");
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
            JSONObject explore = exploreRoot(userData);
            JSONObject outer = explore.getJSONObject("outer");
            JSONObject game = explore.getJSONObject("game");
            JSONObject result = new JSONObject(true);
            result.put("groupId", "");
            result.put("groupCode", "");
            result.put("heritageAbilities", new JSONObject(true));
            if (game != null) {
                JSONObject st = game.getJSONObject("state");
                if (st != null) {
                    result.put("groupId", st.getString("groupId") == null ? "" : st.getString("groupId"));
                    result.put("groupCode", st.getString("groupCode") == null ? "" : st.getString("groupCode"));
                    JSONObject ab = st.getJSONObject("abilities");
                    if (ab != null) {
                        result.put("heritageAbilities", ab);
                    }
                }
            }
            outer.put("lastGameResult", result);
            JSONArray paths = outer.getJSONArray("historyPaths");
            if (paths == null) {
                paths = new JSONArray();
                outer.put("historyPaths", paths);
            }
            JSONObject hp = new JSONObject(true);
            hp.put("success", true);
            hp.put("path", new JSONObject(true));
            paths.add(hp);
            outer.put("isOpen", false);
            explore.put("game", null);
            userDao.setUserData(uid, userData);
            JSONObject outerDelta = new JSONObject(true);
            outerDelta.put("lastGameResult", result);
            outerDelta.put("historyPaths", paths);
            outerDelta.put("isOpen", false);
            JSONObject modified = deltaExplore(outerDelta, null);
            modified.getJSONObject("mainline").getJSONObject("explore").put("game", null);
            return okResponse(modified);
        }
    }

    @PostMapping(value = {"/explore/giveUpGame"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject exGiveUpGame(@RequestHeader(value = "secret", required = false) String secret,
                                   @RequestBody(required = false) JSONObject body,
                                   HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /explore/giveUpGame");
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
            JSONObject explore = exploreRoot(userData);
            JSONObject outer = explore.getJSONObject("outer");
            outer.put("isOpen", false);
            explore.put("game", null);
            userDao.setUserData(uid, userData);
            JSONObject outerDelta = new JSONObject(true);
            outerDelta.put("isOpen", false);
            JSONObject modified = deltaExplore(outerDelta, null);
            modified.getJSONObject("mainline").getJSONObject("explore").put("game", null);
            return okResponse(modified);
        }
    }

    // ---------------------------------------------------------------- siracusaMap

    private static JSONObject siracusaState(JSONObject userData) {
        JSONObject sm = ensureObject(userData, "siracusaMap");
        ensureObject(sm, "area");
        ensureObject(sm, "card");
        JSONObject opera = ensureObject(sm, "opera");
        ensureObject(opera, "like");
        ensureObject(opera, "release");
        if (opera.getJSONArray("releaseList") == null) {
            // no-op; release is an object in the model
        }
        return sm;
    }

    private static JSONObject ensureCard(JSONObject sm, String groupId) {
        JSONObject cards = ensureObject(sm, "card");
        JSONObject card = cards.getJSONObject(groupId);
        if (card == null) {
            card = new JSONObject(true);
            card.put("item", new JSONObject(true));
            card.put("taskRing", new JSONObject(true));
            card.put("state", 1);
            cards.put(groupId, card);
        }
        return card;
    }

    private static JSONObject ensureTaskRing(JSONObject card, String taskId) {
        JSONObject rings = ensureObject(card, "taskRing");
        JSONObject ring = rings.getJSONObject(taskId);
        if (ring == null) {
            ring = new JSONObject(true);
            ring.put("task", new JSONObject(true));
            ring.put("state", 1);
            rings.put(taskId, ring);
        }
        return ring;
    }

    private static JSONObject ensureTask(JSONObject ring, String taskId) {
        JSONObject tasks = ensureObject(ring, "task");
        JSONObject task = tasks.getJSONObject(taskId);
        if (task == null) {
            task = new JSONObject(true);
            task.put("state", 1);
            task.put("option", new JSONArray());
            JSONObject prog = new JSONObject(true);
            prog.put("value", 0);
            prog.put("target", 0);
            task.put("progress", prog);
            tasks.put(taskId, task);
        }
        return task;
    }

    private static JSONObject deltaSiracusa(String key, JSONObject value) {
        JSONObject modified = new JSONObject(true);
        JSONObject sm = new JSONObject(true);
        sm.put(key, value);
        modified.put("siracusaMap", sm);
        return modified;
    }

    @PostMapping(value = {"/siracusaMap/avgOptionSelect"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject smAvgOptionSelect(@RequestHeader(value = "secret", required = false) String secret,
                                        @RequestBody(required = false) JSONObject body,
                                        HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /siracusaMap/avgOptionSelect");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        String groupId = body == null ? "" : body.getString("groupId");
        String taskId = body == null ? "" : body.getString("taskId");
        String optionId = body == null ? "" : body.getString("optionId");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject sm = siracusaState(userData);
            JSONObject card = ensureCard(sm, groupId);
            JSONObject ring = ensureTaskRing(card, taskId);
            JSONObject task = ensureTask(ring, taskId);
            JSONArray opt = new JSONArray();
            opt.add(optionId);
            task.put("option", opt);
            userDao.setUserData(uid, userData);
            JSONObject cardDelta = new JSONObject(true);
            cardDelta.put(groupId, card);
            return okResponse(deltaSiracusa("card", cardDelta));
        }
    }

    @PostMapping(value = {"/siracusaMap/avgTaskFinish"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject smAvgTaskFinish(@RequestHeader(value = "secret", required = false) String secret,
                                      @RequestBody(required = false) JSONObject body,
                                      HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /siracusaMap/avgTaskFinish");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        String groupId = body == null ? "" : body.getString("groupId");
        String taskId = body == null ? "" : body.getString("taskId");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject sm = siracusaState(userData);
            JSONObject card = ensureCard(sm, groupId);
            JSONObject ring = ensureTaskRing(card, taskId);
            JSONObject task = ensureTask(ring, taskId);
            task.put("state", 2);
            ring.put("state", 2);
            userDao.setUserData(uid, userData);
            JSONObject cardDelta = new JSONObject(true);
            cardDelta.put(groupId, card);
            return okResponse(deltaSiracusa("card", cardDelta));
        }
    }

    @PostMapping(value = {"/siracusaMap/avgItemCardGain"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject smAvgItemCardGain(@RequestHeader(value = "secret", required = false) String secret,
                                        @RequestBody(required = false) JSONObject body,
                                        HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /siracusaMap/avgItemCardGain");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        String groupId = body == null ? "" : body.getString("groupId");
        String taskId = body == null ? "" : body.getString("taskId");
        String itemCardId = body == null ? null : body.getString("itemCardId");
        if (itemCardId == null || itemCardId.isEmpty()) {
            return errorOf("itemCardId 不能为空");
        }
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject sm = siracusaState(userData);
            JSONObject card = ensureCard(sm, groupId);
            JSONObject items = ensureObject(card, "item");
            items.put(itemCardId, 1);
            if (taskId != null && !taskId.isEmpty()) {
                JSONObject ring = ensureTaskRing(card, taskId);
                ensureTask(ring, taskId);
            }
            userDao.setUserData(uid, userData);
            JSONObject cardDelta = new JSONObject(true);
            cardDelta.put(groupId, card);
            return okResponse(deltaSiracusa("card", cardDelta));
        }
    }

    @PostMapping(value = {"/siracusaMap/taskRingGainReward"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject smTaskRingGainReward(@RequestHeader(value = "secret", required = false) String secret,
                                           @RequestBody(required = false) JSONObject body,
                                           HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /siracusaMap/taskRingGainReward");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        String groupId = body == null ? "" : body.getString("groupId");
        String taskRingId = body == null ? null : body.getString("taskRingId");
        if (taskRingId == null || taskRingId.isEmpty()) {
            return errorOf("taskRingId 不能为空");
        }
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject sm = siracusaState(userData);
            JSONObject card = ensureCard(sm, groupId);
            JSONObject ring = ensureTaskRing(card, taskRingId);
            ring.put("state", 3);
            userDao.setUserData(uid, userData);
            JSONObject cardDelta = new JSONObject(true);
            cardDelta.put(groupId, card);
            return okResponse(deltaSiracusa("card", cardDelta));
        }
    }

    @PostMapping(value = {"/siracusaMap/operaCommentLike"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject smOperaCommentLike(@RequestHeader(value = "secret", required = false) String secret,
                                         @RequestBody(required = false) JSONObject body,
                                         HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /siracusaMap/operaCommentLike");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        String operaId = body == null ? "" : body.getString("operaId");
        String commentId = body == null ? null : body.getString("commentId");
        if (commentId == null || commentId.isEmpty()) {
            return errorOf("commentId 不能为空");
        }
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject sm = siracusaState(userData);
            JSONObject opera = ensureObject(sm, "opera");
            JSONObject like = ensureObject(opera, "like");
            boolean isNew = !like.containsKey(commentId);
            like.put(commentId, operaId == null ? "" : operaId);
            if (isNew) {
                opera.put("total", opera.getIntValue("total") + 1);
            }
            userDao.setUserData(uid, userData);
            JSONObject oDelta = new JSONObject(true);
            oDelta.put("like", like);
            oDelta.put("total", opera.getIntValue("total"));
            return okResponse(deltaSiracusa("opera", oDelta));
        }
    }

    @PostMapping(value = {"/siracusaMap/cardSelect"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject smCardSelect(@RequestHeader(value = "secret", required = false) String secret,
                                   @RequestBody(required = false) JSONObject body,
                                   HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /siracusaMap/cardSelect");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        String groupId = body == null ? "" : body.getString("groupId");
        String cardId = body == null ? "" : body.getString("cardId");
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = reload(uid);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = JSONObject.parseObject(fresh.getUser());
            JSONObject sm = siracusaState(userData);
            JSONObject card = ensureCard(sm, groupId);
            card.put("state", 2);
            JSONObject items = ensureObject(card, "item");
            if (cardId != null && !cardId.isEmpty() && !items.containsKey(cardId)) {
                items.put(cardId, 1);
            }
            userDao.setUserData(uid, userData);
            JSONObject cardDelta = new JSONObject(true);
            cardDelta.put(groupId, card);
            return okResponse(deltaSiracusa("card", cardDelta));
        }
    }
}
