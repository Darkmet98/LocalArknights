package com.hypergryph.arknights.game.sandbox;

import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;

import java.util.UUID;

import static com.hypergryph.arknights.game.sandbox.SandboxV2Engine.asArray;
import static com.hypergryph.arknights.game.sandbox.SandboxV2Engine.asInt;
import static com.hypergryph.arknights.game.sandbox.SandboxV2Engine.asObject;
import static com.hypergryph.arknights.game.sandbox.SandboxV2Engine.asString;
import static com.hypergryph.arknights.game.sandbox.SandboxV2Engine.now;

/**
 * G-04: los 31 endpoints restantes de /sandboxPerm/sandboxV2 sobre el estado
 * sandbox_1 (SandboxV2Engine). Implementación de estado; donde el cliente usa
 * un shape de tabla/azar no deducible se aproxima y se documenta en ESTADO.md.
 */
final class SandboxV2Extra {
    private SandboxV2Extra() {
    }

    static boolean dispatch(SandboxV2Ops.Ctx c, String ep) {
        switch (ep) {
            case "alchemy": alchemy(c); return true;
            case "baseUpgrade": baseUpgrade(c); return true;
            case "cook": cook(c); return true;
            case "discardAp": discardAp(c); return true;
            case "eatFood": eatFood(c); return true;
            case "enterChallenge": enterChallenge(c); return true;
            case "exitChallenge": exitChallenge(c); return true;
            case "getChallengeReward": getChallengeReward(c); return true;
            case "load": loadArchive(c); return true;
            case "monthBattleStart": monthBattleStart(c); return true;
            case "monthBattleFinish": monthBattleFinish(c); return true;
            case "racing/battleStart": racingBattleStart(c); return true;
            case "racing/battleFinish": racingBattleFinish(c); return true;
            case "racing/learnTalent": racingLearnTalent(c); return true;
            case "racing/register": racingRegister(c); return true;
            case "racing/release": racingRelease(c); return true;
            case "racing/saveMark": racingSaveMark(c); return true;
            case "removeSupply": removeSupply(c); return true;
            case "setSupply": setSupply(c); return true;
            case "riftClose": riftClose(c); return true;
            case "riftCreate": riftCreate(c); return true;
            case "riftSetDifficulty": riftSetDifficulty(c); return true;
            case "riftSetTeam": riftSetTeam(c); return true;
            case "riftSettle": riftSettle(c); return true;
            case "setSquad": setSquad(c); return true;
            case "settleChallenge": settleChallenge(c); return true;
            case "settleDay": settleDay(c); return true;
            case "shopBuy": shopBuy(c); return true;
            case "startMission": startMission(c); return true;
            case "switchMode": switchMode(c); return true;
            case "unlockTech": unlockTech(c); return true;
            default: return false;
        }
    }

    // ---------------------------------------------------------------- helpers

    private static JSONObject sb(SandboxV2Ops.Ctx c) {
        JSONObject detail = asObject(c.table.get("detail"));
        JSONObject v2 = detail == null ? null : asObject(detail.get("SANDBOX_V2"));
        return v2 == null ? null : asObject(v2.get("sandbox_1"));
    }

    private static JSONObject tbl(SandboxV2Ops.Ctx c, String key) {
        Object v = c.table.get(key);
        if (v instanceof JSONObject) {
            return (JSONObject) v;
        }
        JSONObject s = sb(c);
        return s == null ? null : asObject(s.get(key));
    }

    private static JSONArray arrayOf(SandboxV2Ops.Ctx c, String key) {
        Object v = c.table.get(key);
        if (v instanceof JSONArray) {
            return (JSONArray) v;
        }
        JSONObject s = sb(c);
        return s == null ? null : asArray(s.get(key));
    }

    private static JSONObject obj(JSONObject parent, String key) {
        JSONObject o = asObject(parent.get(key));
        if (o == null) {
            o = new JSONObject(true);
            parent.put(key, o);
        }
        return o;
    }

    private static JSONObject material(SandboxV2Ops.Ctx c) {
        return obj(obj(c.state, "bag"), "material");
    }

    private static JSONObject coin(SandboxV2Ops.Ctx c) {
        return obj(obj(c.state, "bank"), "coin");
    }

    private static int matCount(JSONObject mat, String id) {
        return asInt(mat.get(id), 0);
    }

    private static boolean spend(JSONObject mat, String id, int n) {
        int cur = matCount(mat, id);
        if (cur < n) {
            return false;
        }
        mat.put(id, cur - n);
        return true;
    }

    private static void give(SandboxV2Ops.Ctx c, String id, int count) {
        if (id == null || id.isEmpty() || count <= 0) {
            return;
        }
        JSONObject items = asObject(c.table.get("itemData"));
        JSONObject it = items == null ? null : asObject(items.get(id));
        String type = it == null ? "" : asString(it.get("itemType"), "");
        if ("COIN".equals(type)) {
            JSONObject coin = coin(c);
            coin.put(id, asInt(coin.get(id), 0) + count);
        } else {
            JSONObject mat = material(c);
            mat.put(id, asInt(mat.get(id), 0) + count);
        }
    }

    private static String goldItem(SandboxV2Ops.Ctx c) {
        JSONObject bc = tbl(c, "basicConst");
        return bc == null ? "sandbox_1_gold" : asString(bc.get("goldItemId"), "sandbox_1_gold");
    }

    private static void putItemExtra(SandboxV2Ops.Ctx c, String id, int count) {
        JSONObject item = new JSONObject(true);
        item.put("id", id);
        item.put("count", count);
        c.extras.put("item", item);
    }

    // ---------------------------------------------------------------- alchemy

    private static void alchemy(SandboxV2Ops.Ctx c) {
        String recipeId = asString(c.body.get("recipeId"), "");
        int count = Math.max(1, asInt(c.body.get("count"), 1));
        JSONObject recipes = tbl(c, "alchemyRecipeData");
        JSONObject recipe = recipes == null ? null : asObject(recipes.get(recipeId));
        if (recipe == null) {
            return;
        }
        String outId = asString(recipe.get("itemId"), "");
        JSONArray mats = asArray(recipe.get("materials"));
        JSONObject mat = material(c);
        if (mats != null) {
            for (Object mo : mats) {
                JSONObject m = asObject(mo);
                if (m == null) {
                    continue;
                }
                String mid = asString(m.get("itemId"), "");
                int need = asInt(m.get("count"), 0) * count;
                if (matCount(mat, mid) < need) {
                    return;
                }
            }
            for (Object mo : mats) {
                JSONObject m = asObject(mo);
                if (m == null) {
                    continue;
                }
                spend(mat, asString(m.get("itemId"), ""), asInt(m.get("count"), 0) * count);
            }
        }
        give(c, outId, count);
        putItemExtra(c, outId, count);
    }

    // ------------------------------------------------------------- baseUpgrade

    private static void baseUpgrade(SandboxV2Ops.Ctx c) {
        JSONObject base = obj(c.state, "base");
        int lv = asInt(base.get("baseLv"), 1);
        JSONArray table = arrayOf(c, "baseUpdate");
        JSONObject next = null;
        if (table != null) {
            for (Object o : table) {
                JSONObject e = asObject(o);
                if (e != null && asInt(e.get("baseLevel"), -1) == lv + 1) {
                    next = e;
                    break;
                }
            }
        }
        if (next == null) {
            return;
        }
        JSONObject items = asObject(next.get("items"));
        JSONObject mat = material(c);
        if (items != null) {
            for (String id : items.keySet()) {
                int need = asInt(items.get(id), 0);
                if (matCount(mat, id) < need) {
                    return;
                }
            }
            for (String id : items.keySet()) {
                spend(mat, id, asInt(items.get(id), 0));
            }
        }
        base.put("baseLv", lv + 1);
    }

    // ------------------------------------------------------------------- cook

    private static void cook(SandboxV2Ops.Ctx c) {
        int count = Math.max(1, asInt(c.body.get("count"), 1));
        JSONArray main = asArray(c.body.get("main"));
        JSONArray sub = asArray(c.body.get("sub"));
        JSONObject mat = material(c);
        if (main != null) {
            for (Object o : main) {
                String id = String.valueOf(o);
                if (matCount(mat, id) < count) {
                    return;
                }
            }
            for (Object o : main) {
                spend(mat, String.valueOf(o), count);
            }
        }
        JSONObject foodData = tbl(c, "foodData");
        String foodId = "sandbox_1_food_0";
        if (foodData != null && !foodData.isEmpty()) {
            foodId = foodData.keySet().iterator().next();
        }
        String instId = "food_" + System.currentTimeMillis();
        JSONObject food = new JSONObject(true);
        food.put("id", foodId);
        JSONArray subs = new JSONArray();
        if (sub != null) {
            subs.addAll(sub);
        }
        food.put("sub", subs);
        food.put("count", count);
        JSONObject cook = obj(c.state, "cook");
        JSONObject book = obj(cook, "food");
        book.put(instId, food);
        c.extras.put("instId", instId);
        c.extras.put("food", food);
        c.extras.put("newBook", false);
    }

    // ------------------------------------------------------------- eatFood/dine

    private static void eatFood(SandboxV2Ops.Ctx c) {
        int charInstId = asInt(c.body.get("charInstId"), 0);
        String foodInstId = asString(c.body.get("foodInstId"), "");
        JSONObject cook = obj(c.state, "cook");
        JSONObject foods = asObject(cook.get("food"));
        if (foods != null && foodInstId != null && !foodInstId.isEmpty()) {
            foods.remove(foodInstId);
        }
        JSONObject troop = obj(c.state, "troop");
        JSONObject tfood = obj(troop, "food");
        if (charInstId > 0) {
            tfood.put(String.valueOf(charInstId), foodInstId);
        }
    }

    // -------------------------------------------------------- ap / switch mode

    private static void discardAp(SandboxV2Ops.Ctx c) {
        JSONObject game = obj(obj(c.state, "main"), "game");
        game.put("ap", 0);
    }

    private static void switchMode(SandboxV2Ops.Ctx c) {
        int mode = asInt(c.body.get("mode"), 0);
        JSONObject status = obj(c.state, "status");
        status.put("mode", mode);
        status.put("isGuide", mode == 0 && status.getBooleanValue("isGuide"));
    }

    // ------------------------------------------------------------ startMission

    private static void startMission(SandboxV2Ops.Ctx c) {
        String nodeId = asString(c.body.get("nodeId"), "");
        int squadIdx = asInt(c.body.get("squadIdx"), 0);
        if (nodeId.isEmpty()) {
            return;
        }
        JSONObject stage = obj(obj(c.state, "main"), "stage");
        JSONObject nodeMap = obj(stage, "node");
        JSONObject entry = new JSONObject(true);
        entry.put("nodeId", nodeId);
        entry.put("squadIdx", squadIdx);
        nodeMap.put(nodeId, entry);
    }

    // ----------------------------------------------------------------- setSquad

    private static void setSquad(SandboxV2Ops.Ctx c) {
        int index = asInt(c.body.get("index"), 0);
        JSONArray slots = asArray(c.body.get("slots"));
        JSONArray tools = asArray(c.body.get("tools"));
        if (index < 0 || slots == null) {
            return;
        }
        JSONObject troop = obj(c.state, "troop");
        JSONArray squads = asArray(troop.get("squad"));
        if (squads == null) {
            squads = new JSONArray();
            troop.put("squad", squads);
        }
        JSONArray clean = new JSONArray();
        for (Object o : slots) {
            JSONObject s = asObject(o);
            if (s == null) {
                continue;
            }
            JSONObject one = new JSONObject(true);
            one.put("charInstId", asInt(s.get("charInstId"), 0));
            one.put("skillIndex", asInt(s.get("skillIndex"), -1));
            if (s.containsKey("currentEquip")) {
                one.put("currentEquip", s.get("currentEquip"));
            }
            clean.add(one);
        }
        JSONObject sq = new JSONObject(true);
        sq.put("slots", clean);
        sq.put("tools", tools == null ? new JSONArray() : tools);
        while (squads.size() <= index) {
            JSONObject empty = new JSONObject(true);
            empty.put("slots", new JSONArray());
            empty.put("tools", new JSONArray());
            squads.add(empty);
        }
        squads.set(index, sq);
    }

    // ------------------------------------------------------------------ supply

    private static void setSupply(SandboxV2Ops.Ctx c) {
        JSONArray list = asArray(c.body.get("charList"));
        JSONObject supply = obj(c.state, "supply");
        JSONArray chars = new JSONArray();
        if (list != null) {
            for (Object o : list) {
                chars.add(asInt(o, 0));
            }
        }
        supply.put("char", chars);
        supply.put("slotCnt", Math.max(asInt(supply.get("slotCnt"), 0), chars.size()));
        supply.put("enable", !chars.isEmpty());
    }

    private static void removeSupply(SandboxV2Ops.Ctx c) {
        int cid = asInt(c.body.get("charInstId"), 0);
        JSONObject supply = obj(c.state, "supply");
        JSONArray chars = asArray(supply.get("char"));
        if (chars != null) {
            JSONArray out = new JSONArray();
            for (Object o : chars) {
                if (asInt(o, -1) != cid) {
                    out.add(o);
                }
            }
            supply.put("char", out);
            supply.put("enable", !out.isEmpty());
        }
    }

    // --------------------------------------------------------------- settleDay

    private static void settleDay(SandboxV2Ops.Ctx c) {
        JSONObject main = obj(c.state, "main");
        JSONObject game = obj(main, "game");
        game.put("ap", 0);
        JSONObject report = obj(main, "report");
        JSONObject daily = new JSONObject(true);
        daily.put("day", asInt(game.get("day"), 1));
        report.put("daily", daily);
    }

    // ------------------------------------------------------------------- load

    private static void loadArchive(SandboxV2Ops.Ctx c) {
        JSONObject archive = obj(c.state, "archive");
        JSONArray save = asArray(archive.get("save"));
        if (save != null && !save.isEmpty()) {
            Object last = save.get(save.size() - 1);
            if (last instanceof JSONObject) {
                JSONObject snap = (JSONObject) last;
                for (String k : snap.keySet()) {
                    Object v = snap.get(k);
                    if (v instanceof JSONObject && c.state.containsKey(k)
                            && c.state.get(k) instanceof JSONObject) {
                        c.state.put(k, v);
                    }
                }
            }
        }
        archive.put("loadTs", now());
        archive.put("loadTimes", asInt(archive.get("loadTimes"), 0) + 1);
    }

    // ------------------------------------------------------------------ shopBuy

    private static void shopBuy(SandboxV2Ops.Ctx c) {
        int index = asInt(c.body.get("index"), -1);
        int count = Math.max(1, asInt(c.body.get("count"), 1));
        JSONObject shop = obj(c.state, "shop");
        JSONArray slots = asArray(shop.get("slots"));
        if (slots == null || index < 0 || index >= slots.size()) {
            return;
        }
        JSONObject slot = asObject(slots.get(index));
        if (slot == null) {
            return;
        }
        String goodId = asString(slot.get("goodId"), asString(slot.get("id"), ""));
        JSONObject goods = tbl(c, "shopGoodData");
        JSONObject def = goods == null ? null : asObject(goods.get(goodId));
        String itemId = def != null ? asString(def.get("itemId"), "") : asString(slot.get("itemId"), "");
        int unit = def != null ? asInt(def.get("value"), 0) : asInt(slot.get("price"), asInt(slot.get("value"), 0));
        int unitCount = def != null ? Math.max(1, asInt(def.get("count"), 1)) : 1;
        if (itemId.isEmpty()) {
            return;
        }
        int stock = slot.containsKey("count") ? asInt(slot.get("count"), 0)
                : (slot.containsKey("stock") ? asInt(slot.get("stock"), 0) : Integer.MAX_VALUE);
        if (stock < count) {
            return;
        }
        int totalCost = unit * count;
        String coinId = goldItem(c);
        JSONObject coins = coin(c);
        if (totalCost > 0 && asInt(coins.get(coinId), 0) < totalCost) {
            return;
        }
        if (totalCost > 0) {
            coins.put(coinId, asInt(coins.get(coinId), 0) - totalCost);
        }
        int giveCount = unitCount * count;
        give(c, itemId, giveCount);
        if (stock != Integer.MAX_VALUE) {
            int left = stock - count;
            if (slot.containsKey("count")) {
                slot.put("count", left);
            } else {
                slot.put("stock", left);
            }
            if (left <= 0) {
                slots.remove(index);
            }
        }
        putItemExtra(c, itemId, giveCount);
    }

    // ------------------------------------------------------------------- tech

    private static void unlockTech(SandboxV2Ops.Ctx c) {
        String techId = asString(c.body.get("techId"), "");
        JSONObject dev = tbl(c, "developmentData");
        JSONObject def = dev == null ? null : asObject(dev.get(techId));
        if (def == null) {
            return;
        }
        JSONObject tech = obj(c.state, "tech");
        JSONArray unlock = asArray(tech.get("unlock"));
        if (unlock == null) {
            unlock = new JSONArray();
            tech.put("unlock", unlock);
        }
        if (unlock.contains(techId)) {
            return;
        }
        int cost = asInt(def.get("tokenCost"), 0);
        int token = asInt(tech.get("token"), 0);
        if (token < cost) {
            return;
        }
        tech.put("token", token - cost);
        unlock.add(techId);
    }

    // -------------------------------------------------------------- challenge

    private static void enterChallenge(SandboxV2Ops.Ctx c) {
        JSONObject ch = obj(c.state, "challenge");
        JSONObject game = obj(obj(c.state, "main"), "game");
        ch.put("status", 1);
        ch.put("cur", asInt(game.get("day"), 1));
        ch.put("hasEnteredOnce", true);
        obj(c.state, "status").put("isChallenge", true);
    }

    private static void exitChallenge(SandboxV2Ops.Ctx c) {
        JSONObject ch = obj(c.state, "challenge");
        ch.put("status", 0);
        obj(c.state, "status").put("isChallenge", false);
    }

    private static void settleChallenge(SandboxV2Ops.Ctx c) {
        JSONObject ch = obj(c.state, "challenge");
        Object cur = ch.get("cur");
        if (cur != null) {
            ch.put("last", cur);
            JSONObject best = asObject(ch.get("best"));
            int curDay = asInt(cur, 0);
            if (best == null || curDay > asInt(best.get("day"), 0)) {
                JSONObject nb = new JSONObject(true);
                nb.put("day", curDay);
                ch.put("best", nb);
            }
        }
        ch.put("cur", null);
        ch.put("status", 0);
        ch.put("hasSettleDayDoc", true);
        obj(c.state, "status").put("isChallenge", false);
    }

    private static void getChallengeReward(SandboxV2Ops.Ctx c) {
        JSONArray ids = asArray(c.body.get("rewardIds"));
        if (ids == null) {
            return;
        }
        JSONObject ch = obj(c.state, "challenge");
        JSONObject reward = obj(ch, "reward");
        JSONObject cmd = tbl(c, "challengeModeData");
        JSONObject rewardsTable = cmd == null ? null : asObject(cmd.get("challengeModeRewardData"));
        JSONArray items = new JSONArray();
        for (Object o : ids) {
            String rid = String.valueOf(o);
            if (reward.containsKey(rid)) {
                continue;
            }
            JSONObject def = rewardsTable == null ? null : asObject(rewardsTable.get(rid));
            if (def == null) {
                continue;
            }
            JSONArray list = asArray(def.get("rewardItemList"));
            if (list != null) {
                for (Object ro : list) {
                    JSONObject rw = asObject(ro);
                    if (rw == null) {
                        continue;
                    }
                    String id = asString(rw.get("id"), "");
                    int cnt = asInt(rw.get("count"), 0);
                    String type = asString(rw.get("type"), "");
                    if ("SANDBOX_TOKEN".equals(type)) {
                        JSONObject bank = obj(c.state, "bank");
                        JSONObject coin = obj(bank, "coin");
                        coin.put(id, asInt(coin.get(id), 0) + cnt);
                    } else {
                        give(c, id, cnt);
                    }
                    JSONObject item = new JSONObject(true);
                    item.put("type", type);
                    item.put("id", id);
                    item.put("count", cnt);
                    items.add(item);
                }
            }
            reward.put(rid, 1);
        }
        c.extras.put("items", items);
    }

    // ----------------------------------------------------------- month battles

    private static void monthBattleStart(SandboxV2Ops.Ctx c) {
        JSONObject out = new JSONObject(true);
        out.put("battleId", UUID.randomUUID().toString());
        out.put("extraRunes", new JSONArray());
        for (String k : out.keySet()) {
            c.extras.put(k, out.get(k));
        }
    }

    private static void monthBattleFinish(SandboxV2Ops.Ctx c) {
        c.extras.put("rewards", new JSONArray());
    }

    // ------------------------------------------------------------------ racing

    private static JSONObject racingBag(SandboxV2Ops.Ctx c, boolean tmp) {
        JSONObject racing = obj(c.state, "racing");
        JSONObject bag = obj(racing, tmp ? "bagTmp" : "bag");
        obj(bag, "racer");
        return bag;
    }

    private static void racingRegister(SandboxV2Ops.Ctx c) {
        String instId = asString(c.body.get("instId"), "");
        if (instId.isEmpty()) {
            return;
        }
        JSONObject racer = obj(racingBag(c, false), "racer");
        racer.put(instId, asInt(racer.get(instId), 0) + 1);
    }

    private static void racingRelease(SandboxV2Ops.Ctx c) {
        JSONArray ids = asArray(c.body.get("instIds"));
        boolean tmp = c.body.getBooleanValue("tmp");
        if (ids == null) {
            return;
        }
        JSONObject racer = obj(racingBag(c, tmp), "racer");
        for (Object o : ids) {
            racer.remove(String.valueOf(o));
        }
    }

    private static void racingLearnTalent(SandboxV2Ops.Ctx c) {
        String instId = asString(c.body.get("instId"), "");
        if (instId.isEmpty()) {
            return;
        }
        JSONObject racing = obj(c.state, "racing");
        int token = asInt(racing.get("token"), 0);
        if (token <= 0) {
            return;
        }
        racing.put("token", token - 1);
        JSONObject racer = obj(racingBag(c, false), "racer");
        racer.put(instId, asInt(racer.get(instId), 0) + 1);
    }

    private static void racingSaveMark(SandboxV2Ops.Ctx c) {
        String instId = asString(c.body.get("instId"), "");
        boolean mark = c.body.getBooleanValue("mark");
        if (instId.isEmpty()) {
            return;
        }
        JSONObject racer = obj(racingBag(c, true), "racer");
        if (mark) {
            racer.put(instId, 1);
        } else {
            racer.remove(instId);
        }
    }

    private static void racingBattleStart(SandboxV2Ops.Ctx c) {
        String instId = asString(c.body.get("instId"), "");
        c.extras.put("battleId", UUID.randomUUID().toString());
        c.extras.put("myRacer", instId);
        c.extras.put("racers", new JSONArray());
        c.extras.put("extraRunes", new JSONArray());
    }

    private static void racingBattleFinish(SandboxV2Ops.Ctx c) {
        c.extras.put("giveUp", false);
        c.extras.put("myRacer", "");
        c.extras.put("myMedalId", "");
        c.extras.put("rankList", new JSONArray());
        c.extras.put("isNewBest", false);
        c.extras.put("bestTime", 0);
        c.extras.put("rewards", new JSONArray());
    }

    // -------------------------------------------------------------------- rift

    private static JSONObject reservation(SandboxV2Ops.Ctx c) {
        JSONObject info = obj(c.state, "riftInfo");
        JSONObject res = asObject(info.get("reservation"));
        if (res == null) {
            res = new JSONObject(true);
            info.put("reservation", res);
        }
        return res;
    }

    private static void riftSetDifficulty(SandboxV2Ops.Ctx c) {
        String diff = asString(c.body.get("difficulty"), "");
        JSONObject res = reservation(c);
        res.put("difficulty", diff);
    }

    private static void riftSetTeam(SandboxV2Ops.Ctx c) {
        String team = asString(c.body.get("team"), "");
        JSONObject res = reservation(c);
        res.put("team", team);
    }

    private static void riftCreate(SandboxV2Ops.Ctx c) {
        JSONObject info = obj(c.state, "riftInfo");
        JSONObject res = asObject(info.get("reservation"));
        JSONObject gi = new JSONObject(true);
        gi.put("difficulty", res == null ? "" : asString(res.get("difficulty"), ""));
        gi.put("team", res == null ? "" : asString(res.get("team"), ""));
        gi.put("startTs", now());
        gi.put("day", 1);
        info.put("gameInfo", gi);
        info.put("reservation", null);
        obj(c.state, "status").put("isRift", true);
    }

    private static void riftSettle(SandboxV2Ops.Ctx c) {
        JSONObject info = obj(c.state, "riftInfo");
        Object gi = info.get("gameInfo");
        if (gi != null) {
            info.put("settleInfo", gi);
            info.put("gameInfo", null);
        }
        info.put("reservation", null);
        obj(c.state, "status").put("isRift", false);
    }

    private static void riftClose(SandboxV2Ops.Ctx c) {
        JSONObject info = obj(c.state, "riftInfo");
        info.put("reservation", null);
        info.put("gameInfo", null);
        obj(c.state, "status").put("isRift", false);
    }
}
