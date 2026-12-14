/* ==========================================================================
   Kab 原型 · 共享 Mock 数据与工具
   说明：纯前端模拟，无后端依赖。所有页面通过 window.KAB_MOCK 读取数据。
   ========================================================================== */

(function (global) {
  'use strict';

  /* ---------------------------------------------------------------- 通用工具 */

  const rnd = (seed) => {
    let s = seed;
    return () => {
      s = (s * 1103515245 + 12345) & 0x7fffffff;
      return s / 0x7fffffff;
    };
  };

  const pick = (arr, r) => arr[Math.floor(r() * arr.length)];

  const fmtBytes = (bytes) => {
    if (!bytes) return '0 B';
    const units = ['B', 'KB', 'MB', 'GB', 'TB'];
    const i = Math.min(Math.floor(Math.log(bytes) / Math.log(1024)), units.length - 1);
    const v = bytes / Math.pow(1024, i);
    return (v >= 100 || i === 0 ? Math.round(v) : v.toFixed(1)) + ' ' + units[i];
  };

  const fmtDur = (sec) => {
    const h = Math.floor(sec / 3600);
    const m = Math.floor((sec % 3600) / 60);
    const s = Math.floor(sec % 60);
    if (h > 0) return `${h}h ${String(m).padStart(2, '0')}m`;
    if (m > 0) return `${m}m ${String(s).padStart(2, '0')}s`;
    return `${s}s`;
  };

  const fmtTime = (d) => {
    const p = (n) => String(n).padStart(2, '0');
    return `${d.getHours()}:${p(d.getMinutes())}:${p(d.getSeconds())}`;
  };

  /* ------------------------------------------------------------ 项目 / 用户 */

  const projects = [
    { id: 'prj_robot', name: '机器人采集', members: 42 },
    { id: 'prj_grasping', name: '灵巧手抓取', members: 28 },
    { id: 'prj_navigation', name: '室内导航', members: 16 }
  ];

  const users = {
    li: { id: 'u_1001', name: '李标注', role: '标注员', avatar: '李' },
    zhang: { id: 'u_1002', name: '张审核', role: '审核员', avatar: '张' },
    wang: { id: 'u_1003', name: '王质检', role: '质检员', avatar: '王' },
    admin: { id: 'u_1004', name: '李管理', role: '管理员', avatar: '管' }
  };

  /* ------------------------------------------------------------ 标签 / 模板 */

  const categories = [
    { id: 'c_hand', name: '手部', color: '#4ade80', parent: null },
    { id: 'c_obj', name: '目标物体', color: '#60a5fa', parent: null },
    { id: 'c_tool', name: '工具', color: '#fbbf24', parent: null },
    { id: 'c_grip', name: '夹爪', color: '#f472b6', parent: null },
    { id: 'c_cup', name: '容器', color: '#a78bfa', parent: 'c_obj' }
  ];

  const templates = [
    {
      id: 'tpl_grasp', name: '抓取动作标注', versions: 2, current: 'v2',
      fields: [
        { key: 'action_type', label: '动作类型', type: 'enum', required: true, options: ['抓取', '放置', '递送', '旋拧'] },
        { key: 'success', label: '是否成功', type: 'boolean', required: true, options: ['成功', '失败'] },
        { key: 'occlusion', label: '遮挡程度', type: 'enum', required: true, options: ['无', '部分', '严重'] },
        { key: 'hand_dir', label: '手部朝向', type: 'multi', required: false, options: ['左', '右', '上', '下'] },
        { key: 'note', label: '备注', type: 'text', required: false, options: [] }
      ]
    },
    {
      id: 'tpl_nav', name: '导航路径标注', versions: 1, current: 'v1',
      fields: [
        { key: 'nav_type', label: '导航类型', type: 'enum', required: true, options: ['直线', '转弯', '避障'] },
        { key: 'speed', label: '速度档位', type: 'number', required: true, options: [] }
      ]
    },
    {
      id: 'tpl_grasp_v1', name: '抓取动作标注', versions: 2, current: 'v1',
      fields: [
        { key: 'action_type', label: '动作类型', type: 'enum', required: true, options: ['抓取', '放置'] },
        { key: 'success', label: '是否成功', type: 'boolean', required: true, options: ['成功', '失败'] }
      ]
    }
  ];

  /* -------------------------------------------------------------- 任务池数据 */

  const taskSeed = rnd(20260111);
  const taskStates = ['待领取', '标注中', '待审核', '待质检', '已交付'];

  const tasks = Array.from({ length: 42 }, (_, i) => {
    const n = i + 1;
    const st = pick(taskStates, taskSeed);
    const priority = taskSeed() > 0.82 ? 'P0' : taskSeed() > 0.5 ? 'P1' : 'P2';
    const waitSec = Math.floor(taskSeed() * 20000) + 300;
    return {
      id: 'T10' + String(200 + n),
      episode: 'ep_' + String(n).padStart(4, '0'),
      scene: 'sc_' + String(Math.floor(n / 8) + 1).padStart(2, '0'),
      template: '抓取动作标注 v2',
      objects: Math.floor(taskSeed() * 40) + 8,
      tracks: Math.floor(taskSeed() * 7),
      priority,
      status: st,
      waitSec,
      leaseLeft: st === '标注中' ? Math.floor(taskSeed() * 14000) + 600 : 0,
      reclaim: taskSeed() > 0.9 ? Math.floor(taskSeed() * 3) + 1 : 0,
      submitter: '李标注',
      submitAgo: fmtDur(Math.floor(taskSeed() * 9000) + 120),
      difficulty: taskSeed() > 0.88 ? '高难度' : '常规'
    };
  });

  /* --------------------------------------------------------- 导入 / 数据集 */

  const importTasks = [
    {
      id: 'IMP-014', dataset: '机器人抓取-2026Q1', episodes: 127,
      status: '解析中', progress: 62, owner: '李管理', startedAt: '14:00',
      stages: [
        { name: '解压校验', state: 'done' }, { name: '标定登记', state: 'done' },
        { name: '时间轴对齐', state: 'done' }, { name: '点云转换', state: 'active' },
        { name: '元数据写入', state: 'wait' }, { name: '切分归属', state: 'wait' }
      ]
    },
    {
      id: 'IMP-013', dataset: '抓取-2025Q4', episodes: 96,
      status: '已完成', progress: 100, owner: '王管理', startedAt: '09:12',
      stages: [
        { name: '解压校验', state: 'done' }, { name: '标定登记', state: 'done' },
        { name: '时间轴对齐', state: 'done' }, { name: '点云转换', state: 'done' },
        { name: '元数据写入', state: 'done' }, { name: '切分归属', state: 'done' }
      ]
    },
    {
      id: 'IMP-012', dataset: '抓取-2025Q4', episodes: 96,
      status: '部分失败', progress: 78, owner: '王管理', startedAt: '昨日',
      stages: [
        { name: '解压校验', state: 'done' }, { name: '标定登记', state: 'error' },
        { name: '时间轴对齐', state: 'wait' }, { name: '点云转换', state: 'wait' },
        { name: '元数据写入', state: 'wait' }, { name: '切分归属', state: 'wait' }
      ],
      failures: [
        { ep: 'ep_0089', reason: '标定矩阵格式错误：期望 4x4，实际 3x3' },
        { ep: 'ep_0091', reason: 'lidar 通道帧数与 manifest 声明不一致（实际 22 / 声明 24）' }
      ]
    }
  ];

  const manifestEpisodes = Array.from({ length: 128 }, (_, i) => {
    const n = i + 1;
    const r = rnd(1000 + n);
    const chCount = n === 37 ? 3 : 4;
    const frames = 88 + Math.floor(r() * 24);
    const hasCalIssue = n === 37 || n === 89;
    return {
      id: 'ep_' + String(n).padStart(4, '0'),
      scene: 'sc_' + String(Math.floor((n - 1) / 8) + 1).padStart(2, '0'),
      frames,
      channels: chCount,
      totalChannels: 4,
      calib: hasCalIssue ? '缺失' : '完整',
      calibOk: !hasCalIssue,
      check: hasCalIssue ? (n === 37 ? 'warn' : 'warn') : 'ok',
      fps: 30,
      lidarFps: n === 89 ? 10 : 10,
      duration: +(frames / 30).toFixed(1),
      selected: n !== 38,
      channelsDetail: [
        { type: '相机', name: 'front.mp4', frames, fps: '30fps', size: 118 * 1024 * 1024, ok: true },
        { type: '相机', name: 'side.mp4', frames, fps: '30fps', size: 96 * 1024 * 1024, ok: true },
        { type: '点云', name: 'points.pcd', frames: Math.round(frames / 3), fps: '10fps', size: 342 * 1024 * 1024, ok: n !== 37 },
        { type: 'IMU', name: 'imu.csv', frames: frames * 160, fps: '4800Hz', size: 2.4 * 1024 * 1024, ok: true }
      ],
      calibration: {
        matrix: '1.0000  0.0000  0.0000  0.0000\n0.0000  1.0000  0.0000  0.0000\n0.0000  0.0000  1.0000  0.0000\n0.0000  0.0000  0.0000  1.0000',
        timeOffset: '+0.012 s',
        frame: 'root_lidar',
        missing: hasCalIssue
      }
    };
  });

  const warnings = [
    { ep: 'ep_0037', text: '缺少 lidar 通道的 calibration → 将使用上次标定', level: 'warn' },
    { ep: 'ep_0089', text: '相机帧率 30fps，点云 10fps → 插值对齐', level: 'warn' }
  ];

  /* ------------------------------------------------- language_instruction（双模式） */

  const languageModes = [
    { key: 'A', label: '受控词汇 / 固定句式', alias: 'LeRobot / GR00T 路径',
      desc: '词表先行，episode 级从锁定词表中选择，禁止自由撰写。适用于需要干净可复现信号的微调数据。' },
    { key: 'B', label: '众包多指令', alias: 'DROID 路径',
      desc: '同一 episode 分发最多 3 席独立撰写，互不可见。LLM 仅提供归一化建议，不自动替换。适用于语言鲁棒性预训练。' }
  ];

  const instructionWordTable = [
    { id: 'w1', text: 'pick up the red cube', category: 'pick', lang: 'en' },
    { id: 'w2', text: 'place the blue cup on the table', category: 'place', lang: 'en' },
    { id: 'w3', text: 'open the drawer', category: 'manipulate', lang: 'en' },
    { id: 'w4', text: 'push the green block to the target', category: 'push', lang: 'en' },
    { id: 'w5', text: 'rotate the knob clockwise', category: 'rotate', lang: 'en' },
    { id: 'w6', text: 'transfer the bottle from left to right', category: 'transfer', lang: 'en' }
  ];

  const instructionSessions = [
    { ep: 'ep_0007', mode: 'A', selectedText: 'pick up the red cube', status: 'locked', llmSuggestion: null, submittedBy: '李标注', submittedAt: '14:12' },
    { ep: 'ep_0008', mode: 'B', seats: [
        { seat: 1, text: 'grasp the red mug', status: 'draft', llmSuggestion: 'grasp the red mug', adopted: null },
        { seat: 2, text: 'pick up the red cup', status: 'draft', llmSuggestion: 'pick up the red cup', adopted: null },
        { seat: 3, text: 'take the red cup', status: 'pending', llmSuggestion: 'pick up the red cup', adopted: null }
      ], status: 'in_progress', submittedBy: null, submittedAt: null }
  ];

  const goldenSet = [
    { ep: 'ep_0005', instruction: 'pick up the black bowl', reward: 1, isTerminal: true, labeledBy: 'expert', locked: true },
    { ep: 'ep_0011', instruction: 'place the cup on the coaster', reward: 1, isTerminal: true, labeledBy: 'expert', locked: true },
    { ep: 'ep_0023', instruction: 'open the cabinet door', reward: 0, isTerminal: false, labeledBy: 'expert', locked: true }
  ];

  /* ------------------------------------------------- Episode 成功判定（reward / is_terminal） */

  const episodeJudgments = [
    { ep: 'ep_0007', isLast: true, isTerminal: true, reward: 1, successLabeledBy: 'human', referenceScore: 5, verdict: '成功', reason: '', reviewed: false },
    { ep: 'ep_0008', isLast: true, isTerminal: false, reward: null, successLabeledBy: null, referenceScore: 2, verdict: '失败（超时截断）', reason: '未在时限内完成抓取', reviewed: false },
    { ep: 'ep_0012', isLast: false, isTerminal: false, reward: null, successLabeledBy: null, referenceScore: 3, verdict: '无法判定', reason: '视频在关键帧丢失', reviewed: true }
  ];

  const judgmentOptions = [
    { key: 'success', label: '成功', desc: '任务在 episode 内完成' },
    { key: 'fail_incomplete', label: '失败（任务未完成）', desc: '未完成预定义目标' },
    { key: 'fail_timeout', label: '失败（超时截断）', desc: 'is_last=True 但未成功，is_terminal 保持 false' },
    { key: 'undetermined', label: '无法判定', desc: '关键帧缺失或视角遮挡，需 L3 复核' }
  ];

  /* ------------------------------------------------- 点云语义分割 */

  const pcSemanticCategories = [
    { id: 'seg_hand', name: '手部', color: '#4ade80' },
    { id: 'seg_obj', name: '目标物体', color: '#60a5fa' },
    { id: 'seg_container', name: '容器', color: '#a78bfa' },
    { id: 'seg_tool', name: '工具', color: '#fbbf24' },
    { id: 'seg_background', name: '背景', color: '#94a3b8' }
  ];

  const pcSegmentationMock = {
    ep: 'ep_0007', frame: 128,
    aiMask: { category: '目标物体', confidence: 0.87, iouReference: 0.82 },
    positivePoints: [ { x: 520, y: 340 }, { x: 535, y: 355 } ],
    negativePoints: [ { x: 560, y: 320 }, { x: 490, y: 380 } ],
    userEdits: 3, iouCurrent: 0.94, accuracyCurrent: 0.97,
    triViews: [ { name: '俯视', active: true }, { name: '前视', active: false }, { name: '侧视', active: false } ],
    passesQc: false   // IoU ≥ 0.95 且 准确率 ≥ 98% 才通过
  };

  /* ------------------------------------------------- 6D 位姿 / 抓取姿态 */

  const graspPoseCandidates = [
    { id: 'g1', rank: 1, confidence: 0.92, translation: [ 0.412, 0.208, 0.145 ], quaternion: [ 0.707, 0, 0, 0.707 ], feasible: true, warning: null },
    { id: 'g2', rank: 2, confidence: 0.84, translation: [ 0.438, 0.195, 0.152 ], quaternion: [ 0.653, 0.271, 0.271, 0.653 ], feasible: false, warning: '与桌面碰撞' },
    { id: 'g3', rank: 3, confidence: 0.76, translation: [ 0.401, 0.222, 0.138 ], quaternion: [ 0.5, 0.5, 0.5, 0.5 ], feasible: true, warning: null }
  ];

  const posePrecision = { coordError: 6.2, projError: 2.4, thresholdMm: 8, thresholdPx: 3, status: 'pass' };

  const feasibilityAttrs = [
    { key: 'collision_free', label: '碰撞自由', value: true },
    { key: 'reachable', label: '可达', value: true },
    { key: 'gripper_fit', label: '夹爪适配', value: true }
  ];

  const affordanceAreas = [
    { id: 'af1', label: '可抓取表面', color: 'rgba(74,222,128,0.35)', confidence: 0.88, confirmed: true },
    { id: 'af2', label: '可推动区域', color: 'rgba(96,165,250,0.3)', confidence: 0.72, confirmed: false },
    { id: 'af3', label: '可盛放区域', color: 'rgba(168,85,247,0.35)', confidence: 0.61, confirmed: false }
  ];

  /* ------------------------------------------------- 技能 / 动作阶段 */

  const skillHierarchy = [
    { id: 'skill_pick', label: 'pick', children: [ { id: 'pick_top', label: 'top_grasp' }, { id: 'pick_side', label: 'side_grasp' } ] },
    { id: 'skill_place', label: 'place', children: [ { id: 'place_on', label: 'place_on_surface' }, { id: 'place_in', label: 'place_in_container' } ] },
    { id: 'skill_push', label: 'push', children: [] },
    { id: 'skill_rotate', label: 'rotate', children: [] }
  ];

  const skillStagesMock = [
    { id: 's1', label: 'pick_top', start: 12.4, end: 15.8, confidence: 0.91, boundaryDisputed: false, color: '#4ade80' },
    { id: 's2', label: 'transfer', start: 15.8, end: 21.3, confidence: 0.78, boundaryDisputed: true, color: '#fbbf24' },
    { id: 's3', label: 'place_on_surface', start: 21.3, end: 25.1, confidence: 0.85, boundaryDisputed: false, color: '#60a5fa' }
  ];

  const contactEvents = [
    { time: 15.8, type: '接触', obj: '红色方块', frame: 474 },
    { time: 21.3, type: '释放', obj: '红色方块', frame: 639 }
  ];

  /* ------------------------------------------------- 场景级空间关系与可供性 */

  const spatialRelationsMock = [
    { id: 'r1', subject: '手部', predicate: '支撑', object: '目标物体', confidence: 0.94, locked: false },
    { id: 'r2', subject: '目标物体', predicate: '毗邻', object: '容器', confidence: 0.81, locked: false },
    { id: 'r3', subject: '夹爪', predicate: '包含', object: '目标物体', confidence: 0.67, locked: true }
  ];

  const objectAttributesMock = [
    { id: 'obj_red_cube', name: '红色方块', functions: [ '可抓取', '可推动' ], states: [ '静止' ], operability: [ '仅可从上方接近' ], complete: true },
    { id: 'obj_blue_cup', name: '蓝色杯子', functions: [ '可盛放' ], states: [ '空' ], operability: [ '适合右手抓取' ], complete: false }
  ];

  /* ------------------------------------------------- 质检体系 L1-L4 */

  const qualityLevels = [
    { level: 'L1', name: '自动校验', trigger: '所有提交', executor: '规则引擎', target: '格式、词表合规、必填项、位姿精度、时间戳容差' },
    { level: 'L2', name: '黄金集比对', trigger: '每标注者每批 ≥ 5%', executor: '系统自动', target: '检测与专家答案系统性偏差，触发定向复核' },
    { level: 'L3', name: '交叉复核', trigger: 'L1/L2 触发或随机抽检', executor: '其他标注者 / 高级复核员', target: '共识判定（边界、成功判定、语义类别）' },
    { level: 'L4', name: '专家终审', trigger: '争议项 / “精度存疑”标记', executor: '领域专家', target: '最终裁决，结果回写黄金集池' }
  ];

  const reviewQueueItems = [
    { id: '#T10237', ep: 'ep_0007', objects: 12, tracks: 5, priority: 'P0', ago: '2h 前', submitter: '李标注', conflict: false },
    { id: '#T10238', ep: 'ep_0008', objects: 22, tracks: 3, priority: 'P1', ago: '3h 前', submitter: '李标注', conflict: false },
    { id: '#T10241', ep: 'ep_0012', objects: 9, tracks: 0, priority: 'P1', ago: '5h 前', submitter: '陈标注', conflict: true },
    { id: '#T10244', ep: 'ep_0015', objects: 31, tracks: 8, priority: 'P2', ago: '8h 前', submitter: '李标注', conflict: false }
  ];

  const histories = [
    { ver: 'v4', time: '14:32', user: '张审核', action: '审核驳回', detail: '⚠ 漏标目标', type: 'reject', latest: false },
    { ver: 'v3', time: '14:05', user: '李标注', action: '提交审核', detail: '对象 34 / 轨迹 5', type: 'submit', latest: true },
    { ver: 'v2', time: '13:50', user: '李标注', action: '草稿保存', detail: '（草稿，默认折叠）', type: 'draft', latest: false },
    { ver: 'v1', time: '13:20', user: '李标注', action: '创建草稿', detail: '（草稿，默认折叠）', type: 'draft', latest: false }
  ];

  const deductionRuleItems = [
    { key: 'MISSING_TARGET', name: '漏标目标', score: -10, severe: true, on: false },
    { key: 'BOUNDARY_ERROR', name: '边界错误', score: -3, severe: false, on: false },
    { key: 'CATEGORY_ERROR', name: '类别错误', score: -5, severe: true, on: false },
    { key: 'ATTR_MISSING', name: '属性缺失/错误', score: -2, severe: false, on: false },
    { key: 'TRACK_DISCONTINUITY', name: '轨迹不连续', score: -4, severe: false, on: false },
    { key: 'TIMING_INCONSISTENCY', name: '时序不一致', score: -3, severe: false, on: false },
    { key: 'GEOMETRY_OUT_OF_BOUNDS', name: '几何越界', score: -3, severe: false, on: false },
    { key: 'CHANNEL_OMISSION', name: '通道遗漏', score: -5, severe: true, on: false },
    { key: 'SPEC_VIOLATION', name: '规范违规', score: -3, severe: false, on: false }
  ];

  /* ------------------------------------------------------- 标注工作台 Mock */

  const annotations = [
    { id: 'a1', type: '3D旋转框', category: '手部', color: '#4ade80', frame: 128, track: 3, attrs: { action_type: '抓取', success: '成功', occlusion: '部分', hand_dir: ['左'], note: '抓取后滑落' }, box: { x: 21, y: 33, w: 23, h: 28 }, box3d: { x: 44, y: 26, w: 26, h: 30 } },
    { id: 'a2', type: '3D旋转框', category: '目标物体', color: '#60a5fa', frame: 128, track: 3, attrs: { action_type: '抓取', success: '成功', occlusion: '无', hand_dir: [], note: '' }, box: { x: 52, y: 41, w: 20, h: 22 }, box3d: { x: 63, y: 33, w: 22, h: 26 } },
    { id: 'a3', type: '2D多边形', category: '容器', color: '#a78bfa', frame: 128, track: 0, attrs: { action_type: '放置', success: '成功', occlusion: '严重', hand_dir: ['下'], note: '' }, box: { x: 70, y: 62, w: 18, h: 15 }, box3d: null },
    { id: 'a4', type: '关键点', category: '夹爪', color: '#f472b6', frame: 130, track: 1, attrs: { action_type: '抓取', success: '成功', occlusion: '部分', hand_dir: ['左'], note: '' }, box: { x: 28, y: 47, w: 4, h: 4 }, box3d: null },
    { id: 'a5', type: '轨迹', category: '手部', color: '#4ade80', frame: 128, track: 3, attrs: { action_type: '抓取', success: '成功', occlusion: '部分', hand_dir: [], note: '' }, box: null, box3d: null }
  ];

  const frameMap = {
    camFront: Array.from({ length: 96 }, (_, i) => i),
    side: Array.from({ length: 96 }, (_, i) => i),
    lidar: Array.from({ length: 96 }, (_, i) => Math.floor(i / 3)),
    imu: Array.from({ length: 96 }, (_, i) => i * 160)
  };

  /* ------------------------------------------------------------------ 导出 */

  /* ------------------------------------------------------------ 版本控制 */

  // 5 类版本类型
  const versionTypes = [
    { key: 'A', label: '数据集-导入快照', en: 'DatasetVersion-Import' },
    { key: 'B', label: '数据集-标注切片', en: 'DatasetVersion-Annotation' },
    { key: 'C', label: '模型-外部制品', en: 'ModelVersion-External' },
    { key: 'D', label: '模型-内部训练', en: 'ModelVersion-Internal' },
    { key: 'E', label: '提示词', en: 'PromptVersion' }
  ];

  // 版本列表
  const versions = [
    {
      id: 'dv_001', versionNo: 'v1.2-exp042', type: 'A', typeLabel: '数据集-导入快照',
      name: '机器人抓取-2026Q1 导入版', dataset: '机器人抓取-2026Q1',
      projectId: 'prj_robot', projectName: '机器人采集',
      visibility: 'PROJECT_SHARED', visibilityLabel: '项目共享',
      status: 'ACTIVE', statusLabel: '启用', templateVersion: '抓取动作标注 v2',
      episodes: 128, frames: 12480, sceneCount: 16, split: 'train 96 / val 16 / test 16',
      calibrationVersion: 'cal-v3', createdAt: '2026-01-10 14:22', createdBy: '李管理',
      lineage: 'dv_002 → md_003 → exp_007'
    },
    {
      id: 'dv_002', versionNo: 'v1.3-exp045', type: 'B', typeLabel: '数据集-标注切片',
      name: '机器人抓取-2026Q1 质检回流版', dataset: '机器人抓取-2026Q1',
      projectId: 'prj_robot', projectName: '机器人采集',
      visibility: 'PROJECT_SHARED', visibilityLabel: '项目共享',
      status: 'ACTIVE', statusLabel: '启用', templateVersion: '抓取动作标注 v2',
      episodes: 37, frames: 3180, sceneCount: 5, split: 'train 28 / val 5 / test 4',
      calibrationVersion: 'cal-v3', createdAt: '2026-01-12 10:05', createdBy: '王质检',
      reflow: { sourceExperimentId: 'exp_045', triggerType: 'MANUAL_CONFIRM', triggerTypeLabel: '人工确认', reflowMode: 'SLICE', reflowModeLabel: '切片' },
      lineage: 'exp_045 → dv_002'
    },
    {
      id: 'dv_003', versionNo: 'v1.0-exp001', type: 'A', typeLabel: '数据集-导入快照',
      name: '灵巧手抓取-2025Q4 导入版', dataset: '灵巧手抓取-2025Q4',
      projectId: 'prj_grasping', projectName: '灵巧手抓取',
      visibility: 'CROSS_PROJECT_PUBLIC', visibilityLabel: '跨项目公开',
      status: 'ACTIVE', statusLabel: '启用', templateVersion: '抓取动作标注 v2',
      episodes: 96, frames: 9216, sceneCount: 12, split: 'train 72 / val 12 / test 12',
      calibrationVersion: 'cal-v2', createdAt: '2025-10-22 09:15', createdBy: '王管理',
      lineage: 'md_005 → exp_012'
    },
    {
      id: 'dv_004', versionNo: 'v1.0-exp003', type: 'A', typeLabel: '数据集-导入快照',
      name: '室内导航-2026Q1 导入版', dataset: '室内导航-2026Q1',
      projectId: 'prj_navigation', projectName: '室内导航',
      visibility: 'PROJECT_SHARED', visibilityLabel: '项目共享',
      status: 'ARCHIVED', statusLabel: '已归档', templateVersion: '导航路径标注 v1',
      episodes: 64, frames: 6144, sceneCount: 8, split: 'train 48 / val 8 / test 8',
      calibrationVersion: 'cal-v1', createdAt: '2026-01-08 11:00', createdBy: '李管理',
      lineage: 'md_007 → exp_015'
    },
    {
      id: 'md_003', versionNo: 'v3.1-abl07', type: 'C', typeLabel: '模型-外部制品',
      name: 'GraspNet-Base 微调 v3.1', dataset: '机器人抓取-2026Q1',
      projectId: 'prj_robot', projectName: '机器人采集',
      visibility: 'PROJECT_SHARED', visibilityLabel: '项目共享',
      status: 'ACTIVE', statusLabel: '启用', framework: 'PyTorch 2.1',
      weightsPath: 's3://kab-models/graspnet-v3.1-abl07.pth', sha256: 'a3f2...9d1e',
      hyperparams: '{ lr: 1e-4, epochs: 30, batch: 16, aug: mix }',
      sourceDatasetVersion: 'dv_001', createdAt: '2026-01-11 16:40', createdBy: '算法组',
      lineage: 'dv_001 → md_003 → exp_007/exp_008/exp_009'
    },
    {
      id: 'md_004', versionNo: 'v3.2-abl09', type: 'D', typeLabel: '模型-内部训练',
      name: 'GraspNet-Base 微调 v3.2（内部训练）', dataset: '机器人抓取-2026Q1',
      projectId: 'prj_robot', projectName: '机器人采集',
      visibility: 'PROJECT_SHARED', visibilityLabel: '项目共享',
      status: 'ACTIVE', statusLabel: '启用', framework: 'PyTorch 2.1',
      weightsPath: 's3://kab-models/graspnet-v3.2-abl09.pth', sha256: 'b7e4...1f2c',
      hyperparams: '{ lr: 2e-4, epochs: 40, batch: 16, aug: mix+rotate }',
      trainingJobRef: 'TRAIN-20260112-003', sourceDatasetVersion: 'dv_002',
      createdAt: '2026-01-12 12:20', createdBy: '算法组',
      lineage: 'dv_002 → md_004 → exp_046'
    },
    {
      id: 'pv_001', versionNo: 'v2.0', type: 'E', typeLabel: '提示词',
      name: '抓取场景理解提示词 v2.0', dataset: '—',
      projectId: 'prj_robot', projectName: '机器人采集',
      visibility: 'PROJECT_SHARED', visibilityLabel: '项目共享',
      status: 'ACTIVE', statusLabel: '启用',
      content: '你是具身智能数据标注助手。请基于点云与 2D 图像，识别桌面场景中的抓取目标，输出目标类别、抓取姿态与遮挡程度。要求：优先识别【手部】【目标物体】【容器】三类；对遮挡严重目标标注 confidence 并保留候选框。',
      createdAt: '2026-01-10 15:30', createdBy: '算法组',
      lineage: 'pv_001 → exp_007/exp_012'
    },
    {
      id: 'pv_002', versionNo: 'v1.0', type: 'E', typeLabel: '提示词',
      name: '抓取场景理解提示词 v1.0', dataset: '—',
      projectId: 'prj_robot', projectName: '机器人采集',
      visibility: 'PRIVATE', visibilityLabel: '私有',
      status: 'ARCHIVED', statusLabel: '已归档',
      content: '识别图像中的抓取目标。',
      createdAt: '2025-10-01 10:00', createdBy: '算法组',
      lineage: 'pv_002 → exp_001'
    }
  ];

  // 消融实验列表
  const experiments = [
    {
      id: 'exp_045', ablationGroup: 'abl-grasp-v3', seq: 5, name: 'GraspNet 数据回流消融',
      datasetVersion: 'v1.2-exp042', modelVersion: 'v3.1-abl07', promptVersion: 'v2.0',
      status: 'COMPARED', statusLabel: '已对比',
      metrics: { map2d: 0.742, map3d: 0.681, idSwitch: 0.18, oks: 0.79, miou: 0.52, attrAcc: 0.91 },
      sampleSize: 96, configSnapshot: '{ epochs: 30, aug: mix }',
      createdAt: '2026-01-11 18:00', createdBy: '算法组',
      alert: 'map2d 0.742 < 阈值 0.75 → 触发回流预警'
    },
    {
      id: 'exp_046', ablationGroup: 'abl-grasp-v3', seq: 6, name: 'GraspNet 回流后复测',
      datasetVersion: 'v1.3-exp045', modelVersion: 'v3.2-abl09', promptVersion: 'v2.0',
      status: 'RUNNING', statusLabel: '评估中',
      metrics: { map2d: null, map3d: null, idSwitch: null, oks: null, miou: null, attrAcc: null },
      sampleSize: 37, configSnapshot: '{ epochs: 40, aug: mix+rotate }',
      createdAt: '2026-01-12 12:30', createdBy: '算法组',
      alert: ''
    },
    {
      id: 'exp_012', ablationGroup: 'abl-grip-model', seq: 12, name: '灵巧手抓取模型选型',
      datasetVersion: 'v1.0-exp001', modelVersion: 'v2.0-abl02', promptVersion: 'v2.0',
      status: 'COMPARED', statusLabel: '已对比',
      metrics: { map2d: 0.801, map3d: 0.742, idSwitch: 0.15, oks: 0.83, miou: 0.58, attrAcc: 0.93 },
      sampleSize: 72, configSnapshot: '{ epochs: 25, aug: none }',
      createdAt: '2026-01-09 11:00', createdBy: '算法组',
      alert: ''
    },
    {
      id: 'exp_015', ablationGroup: 'abl-nav-backbone', seq: 15, name: '导航路径 Backbone 消融',
      datasetVersion: 'v1.0-exp003', modelVersion: 'v1.1-abl01', promptVersion: 'v1.0',
      status: 'COMPARED', statusLabel: '已对比',
      metrics: { map2d: 0.689, map3d: 0.612, idSwitch: 0.24, oks: 0.71, miou: 0.47, attrAcc: 0.86 },
      sampleSize: 48, configSnapshot: '{ epochs: 20, aug: none }',
      createdAt: '2026-01-08 14:00', createdBy: '算法组',
      alert: 'map3d 0.612 < 阈值 0.65 → 触发回流预警'
    }
  ];

  // 回流列表
  const reflows = [
    {
      id: 'RF-001', experimentId: 'exp_045', dataset: '机器人抓取-2026Q1',
      triggerType: 'AUTO_THRESHOLD', triggerTypeLabel: '自动预警', reflowMode: 'SLICE', reflowModeLabel: '切片',
      sourceVersion: 'v1.2-exp042', targetVersion: 'v1.3-exp045',
      taskCount: 37, status: '已完成', statusLabel: '已完成', progress: 100,
      createdAt: '2026-01-12 09:30', createdBy: '王质检', confirmedBy: '王质检'
    },
    {
      id: 'RF-002', experimentId: 'exp_015', dataset: '室内导航-2026Q1',
      triggerType: 'AUTO_THRESHOLD', triggerTypeLabel: '自动预警', reflowMode: 'BY_CATEGORY', reflowModeLabel: '按类别',
      sourceVersion: 'v1.0-exp003', targetVersion: '—',
      taskCount: 12, status: '待确认', statusLabel: '待确认', progress: 0,
      createdAt: '2026-01-09 09:00', createdBy: '系统', confirmedBy: '—',
      alertCategories: ['容器', '挡板']
    },
    {
      id: 'RF-003', experimentId: 'exp_046', dataset: '机器人抓取-2026Q1',
      triggerType: 'MANUAL_CONFIRM', triggerTypeLabel: '人工确认', reflowMode: 'FULL', reflowModeLabel: '全量',
      sourceVersion: 'v1.3-exp045', targetVersion: '—',
      taskCount: 128, status: '回流中', statusLabel: '回流标注中', progress: 42,
      createdAt: '2026-01-12 13:00', createdBy: '李管理', confirmedBy: '李管理'
    }
  ];

  // 血缘图谱（DAG 简化，节点 + 边）
  const lineageGraph = {
    nodes: [
      { id: 'dv_001', label: '数据集 v1.2-exp042', type: 'dataset', color: '#60a5fa' },
      { id: 'dv_002', label: '数据集 v1.3-exp045', type: 'dataset', color: '#60a5fa' },
      { id: 'md_003', label: '模型 v3.1-abl07', type: 'model', color: '#4ade80' },
      { id: 'md_004', label: '模型 v3.2-abl09', type: 'model', color: '#4ade80' },
      { id: 'pv_001', label: '提示词 v2.0', type: 'prompt', color: '#fbbf24' },
      { id: 'exp_045', label: '实验 exp_045', type: 'experiment', color: '#f472b6' },
      { id: 'exp_046', label: '实验 exp_046', type: 'experiment', color: '#f472b6' }
    ],
    edges: [
      { from: 'dv_001', to: 'md_003', type: 'MODEL_TRAINED' },
      { from: 'md_003', to: 'exp_045', type: 'ABLATION_COMPARED' },
      { from: 'dv_001', to: 'exp_045', type: 'DATA_DERIVED' },
      { from: 'pv_001', to: 'exp_045', type: 'PROMPT_APPLIED' },
      { from: 'exp_045', to: 'dv_002', type: 'REFLOW_GENERATED' },
      { from: 'dv_002', to: 'md_004', type: 'MODEL_TRAINED' },
      { from: 'dv_002', to: 'exp_046', type: 'DATA_DERIVED' },
      { from: 'md_004', to: 'exp_046', type: 'ABLATION_COMPARED' }
    ]
  };

  global.KAB_MOCK = {
    utils: { rnd, pick, fmtBytes, fmtDur, fmtTime },
    projects, users, categories, templates,
    tasks, taskStates,
    importTasks, manifestEpisodes, warnings,
    reviewQueueItems, histories, deductionRuleItems,
    annotations, frameMap,
    versionTypes, versions, experiments, reflows, lineageGraph,
    languageModes, instructionWordTable, instructionSessions, goldenSet,
    episodeJudgments, judgmentOptions,
    pcSemanticCategories, pcSegmentationMock,
    graspPoseCandidates, posePrecision, feasibilityAttrs, affordanceAreas,
    skillHierarchy, skillStagesMock, contactEvents,
    spatialRelationsMock, objectAttributesMock,
    qualityLevels
  };
})(window);
