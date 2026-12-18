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
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

/**
 * G-01: 客户端 38.7.61 中缺失的「旗标 / 社交 / 小玩法」接口合集。
 *
 * <p>字段与模型取自 dump38（Request/Response 类）与存档模板用户数据（playerData*)：
 * <ul>
 *   <li>/npcAudio/changeLan：PlayerNpcWithAudio（JsonProperty npcShowAudioInfoFlag）</li>
 *   <li>/performanceStory/startStory：PerformanceStoryRequest{storyId}</li>
 *   <li>/invite/{sendInvite,refreshInviteList,processInvite,switchInviteAccept}：
 *       InviteRequest / InvitedRefreshRequest / ProcessInviteRequest / InvitedSettingRequest</li>
 *   <li>/firework/{changeAnimal,savePlateSlots}：FireworkChangeAnimalRequest / FireworkSavePlateSlotRequest</li>
 *   <li>/mainline/{enterCharVoiceRecord,confirmCharVoiceRecordReward}：
 *       FifthAnnivService.MissionArchiveClaimEntryRewardRequest / ClaimNodeRewardRequest</li>
 *   <li>/mainlineClue/{unlockClue,getRewards}：Anniv7thService.Anniv7thUnlockClueRequest / GetRewardsRequest</li>
 *   <li>/charm/setSquad：CharmSetSquadRequest{squad[]}</li>
 *   <li>/templateTrap/setTrapSquad：SetTemplateTrapRequest{trapDomainId,trapSquad[]}</li>
 *   <li>/car/confirmBattleCar：CarConfirmRequest{car: PlayerCartInfo.Cart}</li>
 *   <li>/share/confirmShareMission：ConfirmShareMissionRequest{shareMissionId}</li>
 * </ul>
 */
@RestController
public class simpleCompat {

    private static final Set<String> VOICE_LANGS = new HashSet<>(Arrays.asList(
            "NONE", "JP", "CN_MANDARIN", "EN", "KR", "CN_TOPOLECT",
            "LINKAGE", "ITA", "GER", "RUS", "FRE", "SPA"));

    private static final Set<String> CART_POS = new HashSet<>(Arrays.asList(
            "NONE", "ROOF", "HEADSTOCK", "TRUNK_01", "TRUNK_02",
            "CAR_OS_01", "CAR_OS_02"));

    private static volatile JSONObject ACTIVITY_TABLE = null;
    private static volatile JSONObject MISSION_TABLE = null;

    private static JSONObject loadExcel(String file) {
        try {
            String path = System.getProperty("user.dir") + "/data/excel/" + file;
            return JSONObject.parseObject(new String(Files.readAllBytes(Paths.get(path)), StandardCharsets.UTF_8));
        } catch (Exception e) {
            ArknightsApplication.LOGGER.warn("[simpleCompat] 读取 {} 失败: {}", file, e.toString());
            return null;
        }
    }

    private static JSONObject activityTable() {
        if (ACTIVITY_TABLE == null) {
            synchronized (simpleCompat.class) {
                if (ACTIVITY_TABLE == null) {
                    ACTIVITY_TABLE = loadExcel("activity_table.json");
                }
            }
        }
        return ACTIVITY_TABLE;
    }

    private static JSONObject missionTable() {
        if (MISSION_TABLE == null) {
            synchronized (simpleCompat.class) {
                if (MISSION_TABLE == null) {
                    MISSION_TABLE = loadExcel("mission_table.json");
                }
            }
        }
        return MISSION_TABLE;
    }

    private static JSONObject emptyDelta() {
        JSONObject modified = new JSONObject(true);
        JSONObject deleted = new JSONObject(true);
        JSONObject pdd = new JSONObject(true);
        pdd.put("modified", modified);
        pdd.put("deleted", deleted);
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

    private static JSONObject emptyResponse() {
        return okResponse(new JSONObject(true));
    }

    private static JSONObject errorOf(String message) {
        JSONObject bad = new JSONObject(true);
        bad.put("result", 1);
        bad.put("error", message);
        bad.put("playerDataDelta", emptyDelta());
        return bad;
    }

    /** 校验 secret → Account（未找到返回 null，调用方决定响应）。 */
    private static Account accountOf(String secret, HttpServletResponse response) {
        if (secret == null) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            return null;
        }
        List<Account> accounts = userDao.queryAccountBySecret(secret);
        if (accounts == null || accounts.size() != 1) {
            return null;
        }
        Account a = accounts.get(0);
        if (a.getBan() == 1L) {
            response.setStatus(500);
            return null;
        }
        return a;
    }

    private static JSONObject userOf(Account a) {
        return JSONObject.parseObject(a.getUser());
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

    private static String inviteTypeOf(JSONObject body) {
        Object raw = body == null ? null : body.get("inviteType");
        if (raw == null) {
            return "ACTIVITY";
        }
        if (raw instanceof Number) {
            // PlayerInviteType: ACTIVITY = 0（dump38）
            return "ACTIVITY";
        }
        String s = raw.toString().trim();
        if (s.isEmpty()) {
            return "ACTIVITY";
        }
        try {
            Integer.parseInt(s);
            return "ACTIVITY";
        } catch (Exception ignored) {
            return s.toUpperCase();
        }
    }

    // ---------------------------------------------------------------- npcAudio

    @PostMapping(value = {"/npcAudio/changeLan"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject npcAudioChangeLan(@RequestHeader(value = "secret", required = false) String secret,
                                        @RequestBody(required = false) JSONObject body,
                                        HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /npcAudio/changeLan");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        String id = body == null ? null : body.getString("id");
        if (id == null || id.isEmpty()) {
            id = body == null ? null : body.getString("npcId");
        }
        if (id == null || id.isEmpty()) {
            id = body == null ? null : body.getString("charId");
        }
        String voiceLan = body == null ? null : body.getString("voiceLan");
        if (voiceLan == null) {
            voiceLan = body == null ? null : body.getString("voiceLang");
        }
        if (voiceLan == null) {
            voiceLan = body == null ? null : body.getString("npcShowAudioInfoFlag");
        }
        if (id == null || id.isEmpty() || voiceLan == null || !VOICE_LANGS.contains(voiceLan)) {
            return errorOf("id/voiceLan 参数无效");
        }
        final String idFinal = id;
        final String lanFinal = voiceLan;
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            Account fresh = userDao.queryAccountByUid(uid).isEmpty() ? null : userDao.queryAccountByUid(uid).get(0);
            if (fresh == null) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = userOf(fresh);
            JSONObject npcAudio = ensureObject(userData, "npcAudio");
            JSONObject entry = ensureObject(npcAudio, idFinal);
            entry.put("npcShowAudioInfoFlag", lanFinal);
            userDao.setUserData(uid, userData);
            JSONObject npcDelta = new JSONObject(true);
            JSONObject one = new JSONObject(true);
            one.put("npcShowAudioInfoFlag", lanFinal);
            npcDelta.put(idFinal, one);
            ArknightsApplication.LOGGER.info("[simpleCompat] npcAudio/changeLan uid={} {} -> {}", uid, idFinal, lanFinal);
            return okResponse(modifiedOf("npcAudio", npcDelta));
        }
    }

    // ---------------------------------------------------------- performanceStory

    @PostMapping(value = {"/performanceStory/startStory"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject performanceStoryStart(@RequestHeader(value = "secret", required = false) String secret,
                                            @RequestBody(required = false) JSONObject body,
                                            HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /performanceStory/startStory");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        String storyId = body == null ? null : body.getString("storyId");
        if (storyId == null || storyId.isEmpty()) {
            return errorOf("storyId 不能为空");
        }
        final String storyFinal = storyId;
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            List<Account> list = userDao.queryAccountByUid(uid);
            if (list == null || list.isEmpty()) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = userOf(list.get(0));
            JSONObject ps = ensureObject(userData, "performanceStory");
            JSONObject unlock = ensureObject(ps, "unlock");
            unlock.put(storyFinal, 1);
            userDao.setUserData(uid, userData);
            JSONObject psDelta = new JSONObject(true);
            JSONObject unlockDelta = new JSONObject(true);
            unlockDelta.put(storyFinal, 1);
            psDelta.put("unlock", unlockDelta);
            return okResponse(modifiedOf("performanceStory", psDelta));
        }
    }

    // -------------------------------------------------------------------- invite

    private static JSONObject ensureInviteData(JSONObject userData, String type, String inviteId) {
        JSONObject inviteRoot = ensureObject(userData, "invite");
        JSONObject typeMap = ensureObject(inviteRoot, type);
        JSONObject data = typeMap.getJSONObject(inviteId);
        if (data == null) {
            data = new JSONObject(true);
            data.put("closeAccept", false);
            data.put("newInvite", false);
            data.put("inviteList", new JSONArray());
            typeMap.put(inviteId, data);
        }
        if (!data.containsKey("inviteList") || data.get("inviteList") == null) {
            data.put("inviteList", new JSONArray());
        }
        return data;
    }

    @PostMapping(value = {"/invite/refreshInviteList"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject inviteRefresh(@RequestHeader(value = "secret", required = false) String secret,
                                    @RequestBody(required = false) JSONObject body,
                                    HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /invite/refreshInviteList");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        String inviteId = body == null ? null : body.getString("inviteId");
        if (inviteId == null || inviteId.isEmpty()) {
            return errorOf("inviteId 不能为空");
        }
        final String typeFinal = inviteTypeOf(body);
        final String inviteFinal = inviteId;
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            List<Account> list = userDao.queryAccountByUid(uid);
            if (list == null || list.isEmpty()) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = userOf(list.get(0));
            JSONObject data = ensureInviteData(userData, typeFinal, inviteFinal);
            boolean changed = data.getBooleanValue("newInvite");
            data.put("newInvite", false);
            userDao.setUserData(uid, userData);
            if (!changed) {
                return emptyResponse();
            }
            JSONObject one = new JSONObject(true);
            one.put("newInvite", false);
            JSONObject entryDelta = new JSONObject(true);
            entryDelta.put(inviteFinal, one);
            JSONObject typeDelta = new JSONObject(true);
            typeDelta.put(typeFinal, entryDelta);
            return okResponse(modifiedOf("invite", typeDelta));
        }
    }

    @PostMapping(value = {"/invite/sendInvite"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject inviteSend(@RequestHeader(value = "secret", required = false) String secret,
                                 @RequestBody(required = false) JSONObject body,
                                 HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /invite/sendInvite");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        String inviteId = body == null ? null : body.getString("inviteId");
        String toUidStr = body == null ? null : body.getString("toUid");
        if (inviteId == null || inviteId.isEmpty() || toUidStr == null || toUidStr.isEmpty()) {
            return errorOf("inviteId/toUid 不能为空");
        }
        long toUid;
        try {
            toUid = Long.parseLong(toUidStr.trim());
        } catch (Exception e) {
            return errorOf("toUid 无效");
        }
        final String typeFinal = inviteTypeOf(body);
        final String inviteFinal = inviteId;
        final Long senderUid = account.getUid();
        synchronized (ArknightsApplication.userLock(toUid)) {
            List<Account> targets = userDao.queryAccountByUid(toUid);
            if (targets == null || targets.isEmpty()) {
                JSONObject out = errorOf("目标账户不存在");
                out.put("result", 1);
                return out;
            }
            JSONObject targetData = userOf(targets.get(0));
            JSONObject data = ensureInviteData(targetData, typeFinal, inviteFinal);
            JSONArray list = data.getJSONArray("inviteList");
            if (list == null) {
                list = new JSONArray();
                data.put("inviteList", list);
            }
            JSONObject info = new JSONObject(true);
            info.put("uid", String.valueOf(senderUid));
            info.put("idx", list.size());
            info.put("ts", System.currentTimeMillis() / 1000L);
            info.put("msg", new JSONArray());
            list.add(info);
            data.put("newInvite", true);
            userDao.setUserData(toUid, targetData);
            ArknightsApplication.LOGGER.info("[simpleCompat] invite/sendInvite {} -> uid={} inviteId={} type={}",
                    senderUid, toUid, inviteFinal, typeFinal);
            JSONObject out = emptyResponse();
            out.put("result", 0);
            return out;
        }
    }

    @PostMapping(value = {"/invite/processInvite"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject inviteProcess(@RequestHeader(value = "secret", required = false) String secret,
                                    @RequestBody(required = false) JSONObject body,
                                    HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /invite/processInvite");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        String inviteId = body == null ? null : body.getString("inviteId");
        if (inviteId == null || inviteId.isEmpty()) {
            return errorOf("inviteId 不能为空");
        }
        String fromUid = body == null ? null : body.getString("fromUid");
        int fromIdx = body == null ? -1 : body.getIntValue("fromIdx");
        final String typeFinal = inviteTypeOf(body);
        final String inviteFinal = inviteId;
        final Long uid = account.getUid();
        final String fromFinal = fromUid;
        final int idxFinal = fromIdx;
        synchronized (ArknightsApplication.userLock(uid)) {
            List<Account> listAcc = userDao.queryAccountByUid(uid);
            if (listAcc == null || listAcc.isEmpty()) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = userOf(listAcc.get(0));
            JSONObject data = ensureInviteData(userData, typeFinal, inviteFinal);
            JSONArray list = data.getJSONArray("inviteList");
            boolean removed = false;
            JSONArray remaining = new JSONArray();
            if (list != null) {
                for (int i = 0; i < list.size(); i++) {
                    JSONObject item = list.getJSONObject(i);
                    boolean match = item != null
                            && (fromFinal == null || fromFinal.equals(item.getString("uid")))
                            && (idxFinal < 0 || idxFinal == item.getIntValue("idx"));
                    if (!removed && match) {
                        removed = true;
                        continue;
                    }
                    remaining.add(item);
                }
            }
            if (removed) {
                data.put("inviteList", remaining);
                data.put("newInvite", remaining.size() > 0);
                userDao.setUserData(uid, userData);
            }
            JSONObject out;
            if (removed) {
                JSONObject one = new JSONObject(true);
                one.put("inviteList", remaining);
                one.put("newInvite", remaining.size() > 0);
                JSONObject entryDelta = new JSONObject(true);
                entryDelta.put(inviteFinal, one);
                JSONObject typeDelta = new JSONObject(true);
                typeDelta.put(typeFinal, entryDelta);
                out = okResponse(modifiedOf("invite", typeDelta));
            } else {
                out = emptyResponse();
            }
            out.put("result", removed ? 0 : 1);
            return out;
        }
    }

    @PostMapping(value = {"/invite/switchInviteAccept"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject inviteSwitchAccept(@RequestHeader(value = "secret", required = false) String secret,
                                         @RequestBody(required = false) JSONObject body,
                                         HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /invite/switchInviteAccept");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        String inviteId = body == null ? null : body.getString("inviteId");
        if (inviteId == null || inviteId.isEmpty()) {
            return errorOf("inviteId 不能为空");
        }
        int operate = body.getIntValue("operate");
        final boolean closeAccept = operate != 1;
        final String typeFinal = inviteTypeOf(body);
        final String inviteFinal = inviteId;
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            List<Account> listAcc = userDao.queryAccountByUid(uid);
            if (listAcc == null || listAcc.isEmpty()) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = userOf(listAcc.get(0));
            JSONObject data = ensureInviteData(userData, typeFinal, inviteFinal);
            data.put("closeAccept", closeAccept);
            userDao.setUserData(uid, userData);
            JSONObject one = new JSONObject(true);
            one.put("closeAccept", closeAccept);
            JSONObject entryDelta = new JSONObject(true);
            entryDelta.put(inviteFinal, one);
            JSONObject typeDelta = new JSONObject(true);
            typeDelta.put(typeFinal, entryDelta);
            JSONObject out = okResponse(modifiedOf("invite", typeDelta));
            out.put("result", 0);
            return out;
        }
    }

    // ------------------------------------------------------------------ firework

    @PostMapping(value = {"/firework/changeAnimal"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject fireworkChangeAnimal(@RequestHeader(value = "secret", required = false) String secret,
                                           @RequestBody(required = false) JSONObject body,
                                           HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /firework/changeAnimal");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        String animal = body == null ? null : body.getString("animal");
        if (animal == null || animal.isEmpty()) {
            return errorOf("animal 不能为空");
        }
        JSONObject at = activityTable();
        JSONObject fireworkData = at == null ? null : at.getJSONObject("fireworkData");
        JSONObject animalData = fireworkData == null ? null : fireworkData.getJSONObject("animalData");
        if (animalData != null && !animalData.containsKey(animal)) {
            return errorOf("未知的 animal: " + animal);
        }
        final String animalFinal = animal;
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            List<Account> listAcc = userDao.queryAccountByUid(uid);
            if (listAcc == null || listAcc.isEmpty()) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = userOf(listAcc.get(0));
            JSONObject firework = ensureObject(userData, "firework");
            JSONObject animalObj = ensureObject(firework, "animal");
            animalObj.put("select", animalFinal);
            userDao.setUserData(uid, userData);
            JSONObject animalDelta = new JSONObject(true);
            animalDelta.put("select", animalFinal);
            JSONObject fireworkDelta = new JSONObject(true);
            fireworkDelta.put("animal", animalDelta);
            JSONObject out = okResponse(modifiedOf("firework", fireworkDelta));
            out.put("animal", animalFinal);
            return out;
        }
    }

    @PostMapping(value = {"/firework/savePlateSlots"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject fireworkSavePlateSlots(@RequestHeader(value = "secret", required = false) String secret,
                                             @RequestBody(required = false) JSONObject body,
                                             HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /firework/savePlateSlots");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        JSONArray slots = body == null ? null : body.getJSONArray("slots");
        if (slots == null) {
            return errorOf("slots 不能为空");
        }
        JSONObject at = activityTable();
        JSONObject fireworkData = at == null ? null : at.getJSONObject("fireworkData");
        JSONObject plateData = fireworkData == null ? null : fireworkData.getJSONObject("plateData");
        JSONArray clean = new JSONArray();
        for (int i = 0; i < slots.size(); i++) {
            JSONObject s = slots.getJSONObject(i);
            String pid = s == null ? null : s.getString("id");
            if (pid == null || pid.isEmpty()) {
                return errorOf("slots[" + i + "].id 不能为空");
            }
            if (plateData != null && !plateData.containsKey(pid)) {
                return errorOf("未知的 plate: " + pid);
            }
            JSONObject one = new JSONObject(true);
            one.put("id", pid);
            one.put("idx", s.getIntValue("idx"));
            clean.add(one);
        }
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            List<Account> listAcc = userDao.queryAccountByUid(uid);
            if (listAcc == null || listAcc.isEmpty()) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = userOf(listAcc.get(0));
            JSONObject firework = ensureObject(userData, "firework");
            JSONObject plate = ensureObject(firework, "plate");
            plate.put("slots", clean);
            userDao.setUserData(uid, userData);
            JSONObject plateDelta = new JSONObject(true);
            plateDelta.put("slots", clean);
            JSONObject fireworkDelta = new JSONObject(true);
            fireworkDelta.put("plate", plateDelta);
            return okResponse(modifiedOf("firework", fireworkDelta));
        }
    }

    // ------------------------------------------------------------------ mainline

    @PostMapping(value = {"/mainline/enterCharVoiceRecord"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject mainlineEnterVoiceRecord(@RequestHeader(value = "secret", required = false) String secret,
                                              @RequestBody(required = false) JSONObject body,
                                              HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /mainline/enterCharVoiceRecord");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        String topicId = body == null ? null : body.getString("topicId");
        if (topicId == null || topicId.isEmpty()) {
            return errorOf("topicId 不能为空");
        }
        JSONObject at = activityTable();
        JSONObject archives = at == null ? null : at.getJSONObject("missionArchives");
        if (archives == null || !archives.containsKey(topicId)) {
            return errorOf("未知的 topicId: " + topicId);
        }
        final String topicFinal = topicId;
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            List<Account> listAcc = userDao.queryAccountByUid(uid);
            if (listAcc == null || listAcc.isEmpty()) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = userOf(listAcc.get(0));
            JSONObject mainline = ensureObject(userData, "mainline");
            JSONObject cvr = ensureObject(mainline, "charVoiceRecord");
            JSONObject entry = cvr.getJSONObject(topicFinal);
            if (entry == null) {
                entry = new JSONObject(true);
                entry.put("isOpen", false);
                entry.put("confirmEnterReward", false);
                entry.put("nodes", new JSONObject(true));
                cvr.put(topicFinal, entry);
            }
            boolean already = entry.getBooleanValue("confirmEnterReward");
            JSONObject out;
            if (already) {
                out = emptyResponse();
            } else {
                entry.put("confirmEnterReward", true);
                userDao.setUserData(uid, userData);
                JSONObject entryDelta = new JSONObject(true);
                entryDelta.put("confirmEnterReward", true);
                JSONObject cvrDelta = new JSONObject(true);
                cvrDelta.put(topicFinal, entryDelta);
                JSONObject mainlineDelta = new JSONObject(true);
                mainlineDelta.put("charVoiceRecord", cvrDelta);
                out = okResponse(modifiedOf("mainline", mainlineDelta));
            }
            out.put("reward", new JSONArray());
            return out;
        }
    }

    @PostMapping(value = {"/mainline/confirmCharVoiceRecordReward"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject mainlineConfirmVoiceReward(@RequestHeader(value = "secret", required = false) String secret,
                                                 @RequestBody(required = false) JSONObject body,
                                                 HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /mainline/confirmCharVoiceRecordReward");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        String topicId = body == null ? null : body.getString("topicId");
        String nodeId = body == null ? null : body.getString("nodeId");
        if (topicId == null || topicId.isEmpty() || nodeId == null || nodeId.isEmpty()) {
            return errorOf("topicId/nodeId 不能为空");
        }
        JSONObject at = activityTable();
        JSONObject archives = at == null ? null : at.getJSONObject("missionArchives");
        JSONObject topic = archives == null ? null : archives.getJSONObject(topicId);
        boolean nodeExists = false;
        if (topic != null) {
            JSONArray nodes = topic.getJSONArray("nodes");
            if (nodes != null) {
                for (int i = 0; i < nodes.size(); i++) {
                    JSONObject n = nodes.getJSONObject(i);
                    if (n != null && nodeId.equals(n.getString("nodeId"))) {
                        nodeExists = true;
                        break;
                    }
                }
            }
        }
        if (topic == null || !nodeExists) {
            return errorOf("未知的 topicId/nodeId: " + topicId + "/" + nodeId);
        }
        final String topicFinal = topicId;
        final String nodeFinal = nodeId;
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            List<Account> listAcc = userDao.queryAccountByUid(uid);
            if (listAcc == null || listAcc.isEmpty()) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = userOf(listAcc.get(0));
            JSONObject mainline = ensureObject(userData, "mainline");
            JSONObject cvr = ensureObject(mainline, "charVoiceRecord");
            JSONObject entry = ensureObject(cvr, topicFinal);
            JSONObject nodes = ensureObject(entry, "nodes");
            int state = nodes.getIntValue(nodeFinal);
            // PlayerMissionArchiveNodeState: LOCKED=0, UNLOCKED=1, CLAIMED=2
            JSONObject out;
            if (state != 1) {
                out = emptyResponse();
            } else {
                nodes.put(nodeFinal, 2);
                userDao.setUserData(uid, userData);
                JSONObject nodesDelta = new JSONObject(true);
                nodesDelta.put(nodeFinal, 2);
                JSONObject entryDelta = new JSONObject(true);
                entryDelta.put("nodes", nodesDelta);
                JSONObject cvrDelta = new JSONObject(true);
                cvrDelta.put(topicFinal, entryDelta);
                JSONObject mainlineDelta = new JSONObject(true);
                mainlineDelta.put("charVoiceRecord", cvrDelta);
                out = okResponse(modifiedOf("mainline", mainlineDelta));
            }
            out.put("reward", new JSONArray());
            return out;
        }
    }

    // -------------------------------------------------------------- mainlineClue

    @PostMapping(value = {"/mainlineClue/unlockClue"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject mainlineClueUnlock(@RequestHeader(value = "secret", required = false) String secret,
                                         @RequestBody(required = false) JSONObject body,
                                         HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /mainlineClue/unlockClue");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        String id = body == null ? null : body.getString("id");
        if (id == null || id.isEmpty()) {
            return errorOf("id 不能为空");
        }
        JSONObject at = activityTable();
        JSONObject anniv = at == null ? null : at.getJSONObject("anniv7thData");
        JSONObject clueData = anniv == null ? null : anniv.getJSONObject("clueData");
        if (clueData == null || !clueData.containsKey(id)) {
            return errorOf("未知的 clue: " + id);
        }
        final String idFinal = id;
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            List<Account> listAcc = userDao.queryAccountByUid(uid);
            if (listAcc == null || listAcc.isEmpty()) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = userOf(listAcc.get(0));
            JSONObject mainline = ensureObject(userData, "mainline");
            JSONObject clue = ensureObject(mainline, "clue");
            JSONObject state = ensureObject(clue, "state");
            if (state.getIntValue(idFinal) >= 1) {
                return emptyResponse();
            }
            state.put(idFinal, 1);
            userDao.setUserData(uid, userData);
            JSONObject stateDelta = new JSONObject(true);
            stateDelta.put(idFinal, 1);
            JSONObject clueDelta = new JSONObject(true);
            clueDelta.put("state", stateDelta);
            JSONObject mainlineDelta = new JSONObject(true);
            mainlineDelta.put("clue", clueDelta);
            return okResponse(modifiedOf("mainline", mainlineDelta));
        }
    }

    @PostMapping(value = {"/mainlineClue/getRewards"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject mainlineClueGetRewards(@RequestHeader(value = "secret", required = false) String secret,
                                             @RequestBody(required = false) JSONObject body,
                                             HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /mainlineClue/getRewards");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        JSONArray ids = body == null ? null : body.getJSONArray("ids");
        if (ids == null) {
            return errorOf("ids 不能为空");
        }
        JSONObject at = activityTable();
        JSONObject anniv = at == null ? null : at.getJSONObject("anniv7thData");
        JSONArray rewardData = anniv == null ? null : anniv.getJSONArray("clueRewardData");
        if (rewardData == null) {
            return errorOf("clueRewardData 表缺失");
        }
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            List<Account> listAcc = userDao.queryAccountByUid(uid);
            if (listAcc == null || listAcc.isEmpty()) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = userOf(listAcc.get(0));
            JSONObject mainline = ensureObject(userData, "mainline");
            JSONObject clue = ensureObject(mainline, "clue");
            JSONObject rewardState = ensureObject(clue, "reward");
            JSONObject statusBefore = userData.getJSONObject("status") == null ? null
                    : JSONObject.parseObject(userData.getJSONObject("status").toJSONString());
            JSONObject invBefore = userData.getJSONObject("inventory") == null ? null
                    : JSONObject.parseObject(userData.getJSONObject("inventory").toJSONString());
            JSONArray items = new JSONArray();
            JSONObject rewardDelta = new JSONObject(true);
            for (int i = 0; i < ids.size(); i++) {
                String rid = ids.getString(i);
                if (rid == null || rewardState.getIntValue(rid) >= 1) {
                    continue;
                }
                JSONObject entry = null;
                for (int j = 0; j < rewardData.size(); j++) {
                    JSONObject r = rewardData.getJSONObject(j);
                    if (r != null && rid.equals(r.getString("clueRecordId"))) {
                        entry = r;
                        break;
                    }
                }
                if (entry == null) {
                    continue;
                }
                JSONArray rewards = entry.getJSONArray("rewards");
                if (rewards != null) {
                    for (int k = 0; k < rewards.size(); k++) {
                        JSONObject rw = rewards.getJSONObject(k);
                        if (rw == null) {
                            continue;
                        }
                        JSONObject grant = new JSONObject(true);
                        grant.put("id", rw.getString("id"));
                        grant.put("type", rw.getString("type"));
                        grant.put("count", rw.getIntValue("count"));
                        processArray.handleUserDataChange(grant, userData, uid, -1, null);
                        items.add(grant);
                    }
                }
                rewardState.put(rid, 1);
                rewardDelta.put(rid, 1);
            }
            if (rewardDelta.isEmpty()) {
                JSONObject out = emptyResponse();
                out.put("items", items);
                return out;
            }
            userDao.setUserData(uid, userData);
            JSONObject clueDelta = new JSONObject(true);
            clueDelta.put("reward", rewardDelta);
            JSONObject mainlineDelta = new JSONObject(true);
            mainlineDelta.put("clue", clueDelta);
            JSONObject modified = modifiedOf("mainline", mainlineDelta);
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
            JSONObject out = okResponse(modified);
            out.put("items", items);
            return out;
        }
    }

    // --------------------------------------------------------------------- charm

    @PostMapping(value = {"/charm/setSquad"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject charmSetSquad(@RequestHeader(value = "secret", required = false) String secret,
                                    @RequestBody(required = false) JSONObject body,
                                    HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /charm/setSquad");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        JSONArray squad = body == null ? null : body.getJSONArray("squad");
        if (squad == null) {
            return errorOf("squad 不能为空");
        }
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            List<Account> listAcc = userDao.queryAccountByUid(uid);
            if (listAcc == null || listAcc.isEmpty()) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = userOf(listAcc.get(0));
            JSONObject charm = ensureObject(userData, "charm");
            JSONObject owned = ensureObject(charm, "charms");
            JSONArray clean = new JSONArray();
            for (int i = 0; i < squad.size(); i++) {
                String cid = squad.getString(i);
                if (cid == null || owned.getIntValue(cid) <= 0) {
                    return errorOf("未拥有的护符: " + cid);
                }
                clean.add(cid);
            }
            charm.put("squad", clean);
            userDao.setUserData(uid, userData);
            JSONObject charmDelta = new JSONObject(true);
            charmDelta.put("squad", clean);
            return okResponse(modifiedOf("charm", charmDelta));
        }
    }

    // -------------------------------------------------------------- templateTrap

    @PostMapping(value = {"/templateTrap/setTrapSquad"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject templateTrapSetSquad(@RequestHeader(value = "secret", required = false) String secret,
                                           @RequestBody(required = false) JSONObject body,
                                           HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /templateTrap/setTrapSquad");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        String domainId = body == null ? null : body.getString("trapDomainId");
        JSONArray trapSquad = body == null ? null : body.getJSONArray("trapSquad");
        if (domainId == null || domainId.isEmpty() || trapSquad == null) {
            return errorOf("trapDomainId/trapSquad 不能为空");
        }
        final String domainFinal = domainId;
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            List<Account> listAcc = userDao.queryAccountByUid(uid);
            if (listAcc == null || listAcc.isEmpty()) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = userOf(listAcc.get(0));
            JSONObject tt = ensureObject(userData, "templateTrap");
            JSONObject domains = ensureObject(tt, "domains");
            JSONObject domain = domains.getJSONObject(domainFinal);
            if (domain == null) {
                return errorOf("未知的 trapDomainId: " + domainFinal);
            }
            JSONObject traps = domain.getJSONObject("traps");
            JSONArray clean = new JSONArray();
            for (int i = 0; i < trapSquad.size(); i++) {
                String tid = trapSquad.getString(i);
                if (tid == null || (traps != null && !traps.containsKey(tid))) {
                    return errorOf("未知的 trap: " + tid);
                }
                clean.add(tid);
            }
            domain.put("squad", clean);
            userDao.setUserData(uid, userData);
            JSONObject domainDelta = new JSONObject(true);
            domainDelta.put("squad", clean);
            JSONObject domainsDelta = new JSONObject(true);
            domainsDelta.put(domainFinal, domainDelta);
            JSONObject ttDelta = new JSONObject(true);
            ttDelta.put("domains", domainsDelta);
            JSONObject out = okResponse(modifiedOf("templateTrap", ttDelta));
            out.put("trapDomainId", domainFinal);
            out.put("trapSquad", clean);
            return out;
        }
    }

    // ----------------------------------------------------------------------- car

    @PostMapping(value = {"/car/confirmBattleCar"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject carConfirmBattleCar(@RequestHeader(value = "secret", required = false) String secret,
                                          @RequestBody(required = false) JSONObject body,
                                          HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /car/confirmBattleCar");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        JSONObject car = body == null ? null : body.getJSONObject("car");
        if (car == null) {
            return errorOf("car 不能为空");
        }
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            List<Account> listAcc = userDao.queryAccountByUid(uid);
            if (listAcc == null || listAcc.isEmpty()) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = userOf(listAcc.get(0));
            JSONObject carRoot = ensureObject(userData, "car");
            JSONObject accessories = ensureObject(carRoot, "accessories");
            JSONObject clean = new JSONObject(true);
            for (String key : car.keySet()) {
                if (!CART_POS.contains(key)) {
                    return errorOf("未知的配件位: " + key);
                }
                String accId = car.getString(key);
                if (accId == null || accId.isEmpty()) {
                    continue;
                }
                if (!accessories.containsKey(accId)) {
                    return errorOf("未拥有的配件: " + accId);
                }
                clean.put(key, accId);
            }
            carRoot.put("battleCar", clean);
            userDao.setUserData(uid, userData);
            JSONObject carDelta = new JSONObject(true);
            carDelta.put("battleCar", clean);
            return okResponse(modifiedOf("car", carDelta));
        }
    }

    // --------------------------------------------------------------------- share

    @PostMapping(value = {"/share/confirmShareMission"}, produces = {"application/json;charset=UTF-8"})
    public JSONObject shareConfirmMission(@RequestHeader(value = "secret", required = false) String secret,
                                          @RequestBody(required = false) JSONObject body,
                                          HttpServletRequest request, HttpServletResponse response) {
        ArknightsApplication.LOGGER.info("[" + "/" + ArknightsApplication.getIpAddr(request) + "] /share/confirmShareMission");
        Account account = accountOf(secret, response);
        if (account == null) {
            return errorOf("无法查询到此账户");
        }
        String shareMissionId = body == null ? null : body.getString("shareMissionId");
        if (shareMissionId == null || shareMissionId.isEmpty()) {
            return errorOf("shareMissionId 不能为空");
        }
        JSONObject mt = missionTable();
        JSONObject missions = mt == null ? null : mt.getJSONObject("crossAppShareMissions");
        if (missions == null || !missions.containsKey(shareMissionId)) {
            return errorOf("未知的 shareMissionId: " + shareMissionId);
        }
        final String idFinal = shareMissionId;
        final Long uid = account.getUid();
        synchronized (ArknightsApplication.userLock(uid)) {
            List<Account> listAcc = userDao.queryAccountByUid(uid);
            if (listAcc == null || listAcc.isEmpty()) {
                return errorOf("无法查询到此账户");
            }
            JSONObject userData = userOf(listAcc.get(0));
            JSONObject share = ensureObject(userData, "share");
            JSONObject shareMissions = ensureObject(share, "shareMissions");
            JSONObject data;
            int counter;
            JSONObject existing = shareMissions.getJSONObject(idFinal);
            if (existing == null) {
                data = new JSONObject(true);
                counter = 1;
            } else {
                data = JSONObject.parseObject(existing.toJSONString());
                counter = data.getIntValue("counter") + 1;
            }
            data.put("counter", counter);
            shareMissions.put(idFinal, data);
            userDao.setUserData(uid, userData);
            JSONObject missionDelta = new JSONObject(true);
            missionDelta.put("counter", counter);
            JSONObject idDelta = new JSONObject(true);
            idDelta.put(idFinal, missionDelta);
            JSONObject shareDelta = new JSONObject(true);
            shareDelta.put("shareMissions", idDelta);
            return okResponse(modifiedOf("share", shareDelta));
        }
    }
}
