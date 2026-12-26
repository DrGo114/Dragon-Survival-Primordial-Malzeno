# 更新记录 · Changelog

## 1.0.1 · Native 测试版 / Native playtest

### 中文

- 新增双形态被动「分合有形」。学习后，灭杀剑与霸山盾的四个派生独立冷却，弧刃回天也分别计数。
- 新增「残心」。收招后看准双环重合的时机释放下一招，可使该招速度提高 25%，伤害随技能等级提高 10% 至 35%。按键蓄力可提前开始，松开时判定，蓄满用时缩短至 8 tick（0.4 秒）。
- 重做龙响转。常态沿准星旋冲，沿途造成残日十字斩 35% 的基础伤害。强化后瞬移接十字斩。两种用法都能驱散除劫血外可驱散的负面效果，并留下持续 5 秒、吸引敌人且受击爆炸的龙蜕。
- 调整旋冲和开膛枪的起步与急停。俯视突进触地时，剩余位移沿地面继续。
- 龙形态新增两招隐藏超必杀。猩红浪潮以三束贯墙舰炮击退敌人，撞墙追加伤害。净世之禊瞬移至可见目标附近并砸击周围，可斩杀符合条件的锁定目标。
- 平衡值 ≥ 45 或 ≤ −45 即可使用任一招，每次向零回退 45 点。两招基础威力均为灭亡之歌的 50%。血气蚀烈强化猩红浪潮，无垢尊容强化净世之禊。对应强化下每消耗一枚龙脉增加 10 个百分点，六枚时达到 110%。
- 在「技能配置」中打开隐藏出招表，可查看中英文指令和效果说明。常规技能描述不再透露隐藏招式。

### English

- Both forms can learn Form and Flow. The four wing attacks gain separate cooldowns and count as distinct moves for Arcblade.
- Time your next release as the two rings meet to trigger Zanshin. The move plays 25% faster and deals 10–35% more damage based on rank. Hold-to-charge moves now charge in 8 ticks (0.4 seconds). Start charging during the previous move and time the release.
- Wyrmshift now spins toward your crosshair, dealing 35% of Setting Sun Cross Slash’s base damage along the way. During Bloodlust or Immaculate Majesty, blink straight into a cross slash. Both versions cleanse removable debuffs except Bloodblight and leave a decoy that draws enemies for 5 seconds and explodes when struck.
- The spin dash and Ripper Lance start and stop more sharply. When a downward dash reaches the ground, the remaining movement carries you forward along the surface.
- Dragon form gains two hidden supers. Scarlet Tide fires three wall-piercing beams that knock enemies back and deal extra damage on collision. Misogi blinks to a visible target, slams the surrounding area and can execute the locked target.
- Either super works at 45 Balance or higher, or −45 or lower. Each cast moves Balance 45 points toward zero and deals 50% of Song of Ruin’s base damage. Bloodlust empowers Scarlet Tide, while Immaculate Majesty empowers Misogi. In the matching form, each Dragon Vein spent adds 10 percentage points, up to 110% with six.
- Open the hidden move list in Skill Settings for inputs and effects in English or Chinese. Regular skill descriptions keep the hidden moves a surprise.

## 1.0.0 · 首个正式版 / First release

- Native 为主要维护版本。化龙 1.4 保留独立的成长和战斗配置。
- 化龙开发数据包补齐团子与啮生虫配方，并与化龙 JAR 中的躯体图标和成长属性同步。
- 灭亡之歌每次将平衡值向零推进 40 点，原为 50 点。
- 龙形态与龙娘形态均默认解锁「技能配置」。贯心刺、破军斩、崩山破和开膛枪可分别绑定键盘或鼠标按键。
- 开启架盾射击后，持 TaCZ 枪械或弩架起霸山盾时暂停派生输入，便于瞄准和射击。默认关闭。
- 作者与测试玩家已完成多轮局域网和服务器联机测试，反馈运行稳定。

## English

- Native is the primary build. BeLoong 1.4 retains its own growth and combat settings.
- The BeLoong development pack now includes the dango and Qurio recipes and mirrors the body icons and growth modifiers in its JAR.
- Song of Ruin moves Balance 40 points toward zero per cast, down from 50.
- Both forms start with Skill Settings unlocked. Bind the four wing attacks individually to keyboard or mouse buttons.
- Enable shield fire to pause follow-up inputs while guarding with a TaCZ gun or crossbow in either hand. This option is off by default.
- The author and playtesters reported stable play across multiple LAN and server sessions.

## 版本规则 · Versioning

小更新递增末位（1.0.1），内容更新递增中间位（1.1.0），大更新递增首位（2.0.0）。进位后右侧各位归零。

Increment the last number for minor fixes, the middle number for content updates and the first number for major updates. Reset all following numbers to zero.
