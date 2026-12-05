<script setup lang="ts">
import { computed, onMounted, reactive, ref } from "vue";
import { productApi } from "../product-api";
import { confirm, prompt } from "../dialog";
type Page<T> = { items: T[]; total: number };
type Knowledge = {
  id: number;
  title: string;
  category: string;
  status: string;
  indexStatus: string;
  version: number;
};
type User = {
  id: number;
  account: string;
  nickname: string;
  role: string;
  status: string;
};
type Task = {
  id: number;
  userId: number;
  account: string;
  kind: string;
  status: string;
  retryCount: number;
  createdAt: string;
};
type TaskDetail = Task & {
  scene?: string;
  style?: string;
  device?: string;
  idempotencyKey?: string;
  imageHash?: string;
  resultText?: string;
  errorMessage?: string;
  deadline?: string;
  completedAt?: string;
  traceId?: string;
  promptVersion?: string;
  indexVersion?: number;
  retrievalStatus?: string;
  retrievalDetail?: string;
  citationStatus?: string;
  contractStatus?: string;
  references: {
    knowledgeId: number;
    knowledgeVersion: number;
    title: string;
  }[];
  retrievals?: {
    knowledgeId: number;
    knowledgeVersion: number;
    title: string;
    rank: number;
    fusionScore?: number;
    vectorRank?: number;
    esRank?: number;
    rerankScore?: number;
    degraded?: string;
  }[];
  stages?: { stage: string; detail?: string; createdAt: string }[];
};
type Ledger = {
  id: number;
  userId: number;
  account: string;
  eventType: string;
  availableDelta: number;
  reservedDelta: number;
  referenceKey: string;
  createdAt: string;
};
type Account = {
  userId: number;
  account: string;
  available: number;
  reserved: number;
};
type Audit = {
  id: number;
  account: string;
  action: string;
  targetType: string;
  targetId: string;
  reason: string;
  createdAt: string;
};
type PrivacyRequest = {
  id: number;
  userId: number;
  account: string;
  nickname: string;
  requestType: "EXPORT" | "DELETE";
  status: string;
  details?: string;
  resolution?: string;
  createdAt: string;
  processedAt?: string;
};
type Setting = { key: string; value: string };
type Metrics = {
  evaluation: {
    sampleSize: number;
    relevance: number;
    executable: number;
    citation: number;
  };
  tasks: {
    taskCount: number;
    failureRate: number;
    retryRate: number;
    durationMs: number;
  };
  usage: {
    sampleSize: number;
    promptTokens: number;
    completionTokens: number;
    totalTokens: number;
    estimatedCostMicros: number;
    providerLatencyMs: number;
  };
  rag?: {
    sampleSize: number;
    retrievalSuccessRate: number;
    insufficientRate: number;
    citationValidRate: number;
    contractValidRate: number;
    traceCoverage: number;
  };
};
type Evaluation = {
  id: number;
  taskId: number;
  account: string;
  relevance?: number;
  executable?: number;
  citation?: number;
  notes?: string;
};
type AnalyticsItem = {
  eventName: string;
  eventCount: number;
  userCount: number;
};
type AnalyticsDay = { day: string; eventCount: number };
type Analytics = {
  days: number;
  totalEvents: number;
  totalUsers: number;
  items: AnalyticsItem[];
  daily: AnalyticsDay[];
};
type KnowledgeForm = {
  id?: number;
  title: string;
  category: string;
  summary: string;
  content: string;
  sourceName: string;
  sourceUrl: string;
  author: string;
  licenseNote: string;
};
type Tab =
  | "knowledge"
  | "users"
  | "privacy"
  | "ai"
  | "audit"
  | "settings"
  | "files"
  | "analytics";
type PagedTab =
  | "knowledge"
  | "users"
  | "privacy"
  | "tasks"
  | "evaluations"
  | "accounts"
  | "ledger"
  | "audit";
type IndexJob = {
  id: number;
  entryId: number;
  title: string;
  entryVersion: number;
  indexVersion: number;
  action: string;
  targets: string;
  status: string;
  attempts: number;
  vectorStatus: string;
  esStatus: string;
  vectorError?: string;
  esError?: string;
  segments: number;
  createdAt: string;
};
type IndexInfo = {
  items: IndexJob[];
  total: number;
  paused: boolean;
  activeVersion: number;
  stats: Record<string, number>;
};
type Generation = {
  version: number;
  status: string;
  totalEntries: number;
  succeededEntries: number;
  failedEntries: number;
  createdAt: string;
};
type GenerationInfo = {
  items: Generation[];
  activeVersion: number;
  paused: boolean;
};
type RagEvalSet = { id: number; name: string; description?: string; caseCount: number };
type RagEvalRun = {
  id: number;
  setId: number;
  name: string;
  indexVersion: number;
  status: string;
  kValue: number;
  caseCount: number;
  recallAtK?: number;
  mrr?: number;
  noAnswerRate?: number;
  citationValidRate?: number;
  degradedCount: number;
  avgLatencyMs?: number;
  note?: string;
  createdAt: string;
};
type RagEvalDetail = {
  run: RagEvalRun;
  items: {
    id: number;
    question: string;
    expectedKeywords: string;
    noAnswer: number;
    retrievedDocuments?: string;
    hit: number;
    reciprocalRank: number;
    noAnswerHandled?: number;
    latencyMs?: number;
    degraded?: string;
    error?: string;
  }[];
};
type StorageOverview = {
  byPurpose: { purpose: string; files: number; bytes: number }[];
  totalBytes: number;
  topUsers: { ownerId: number; account: string; files: number; bytes: number }[];
  deletionQueue: { pending: number; retried: number; lastError?: string };
  apkBytes: number;
  apkUsableBytes: number;
  apkTotalBytes: number;
  apkDirectory: string;
};
type AppRelease = {
  id: number;
  versionName: string;
  versionCode: number;
  fileName: string;
  sizeBytes: number;
  sha256: string;
  changelog?: string;
  status: string;
  publishedAt?: string;
  createdAt: string;
};
const PAGE = 20;
const tab = ref<Tab>("knowledge"),
  message = ref(""),
  loading = ref(false);
const knowledge = ref<Knowledge[]>([]),
  users = ref<User[]>([]),
  privacy = ref<PrivacyRequest[]>([]),
  privacyStatus = ref("PENDING"),
  tasks = ref<Task[]>([]),
  audit = ref<Audit[]>([]),
  settings = ref<Setting[]>([]),
  metrics = ref<Metrics | null>(null),
  evaluations = ref<Evaluation[]>([]),
  accounts = ref<Account[]>([]),
  ledger = ref<Ledger[]>([]);
const analyticsDays = ref(7),
  analytics = ref<Analytics | null>(null);
const indexInfo = ref<IndexInfo | null>(null),
  generationInfo = ref<GenerationInfo | null>(null),
  ragSets = ref<RagEvalSet[]>([]),
  ragRuns = ref<RagEvalRun[]>([]),
  ragRunDetail = ref<RagEvalDetail | null>(null),
  ragSetId = ref(0),
  ragK = ref(5),
  storageInfo = ref<StorageOverview | null>(null),
  releases = ref<AppRelease[]>([]),
  uploadingApk = ref(false);
const apkForm = reactive({ versionName: "", versionCode: 1, changelog: "", file: null as File | null });
const editingKnowledge = ref<KnowledgeForm | null>(null),
  selectedTask = ref<TaskDetail | null>(null),
  taskFilters = ref({ status: "", kind: "", userId: "" }),
  ledgerFilters = ref({ eventType: "", userId: "" });
const pageState = reactive<Record<PagedTab, number>>({
  knowledge: 1,
  users: 1,
  privacy: 1,
  tasks: 1,
  evaluations: 1,
  accounts: 1,
  ledger: 1,
  audit: 1,
});
const totalState = reactive<Record<PagedTab, number>>({
  knowledge: 0,
  users: 0,
  privacy: 0,
  tasks: 0,
  evaluations: 0,
  accounts: 0,
  ledger: 0,
  audit: 0,
});
const newUser = reactive({
    account: "",
    nickname: "",
    password: "",
    role: "USER",
    reason: "后台创建账号",
  }),
  creatingUser = ref(false),
  showNewUser = ref(false);
const pagesOf = (key: PagedTab) =>
  Math.max(1, Math.ceil(totalState[key] / PAGE));
const freshKnowledge = (): KnowledgeForm => ({
  title: "",
  category: "摄影知识",
  summary: "",
  content: "",
  sourceName: "",
  sourceUrl: "",
  author: "",
  licenseNote: "",
});
const taskCount = computed(() => totalState.tasks);
function qs(page: number, extra: Record<string, string> = {}) {
  const params = new URLSearchParams({
    page: String(page),
    pageSize: String(PAGE),
  });
  Object.entries(extra).forEach(([key, value]) => {
    if (String(value).trim()) params.set(key, String(value).trim());
  });
  return `?${params}`;
}
async function load() {
  loading.value = true;
  message.value = "";
  try {
    if (tab.value === "knowledge") {
      const [result, jobs, generations] = await Promise.all([
        productApi<Page<Knowledge>>(`/admin/knowledge${qs(pageState.knowledge)}`),
        productApi<IndexInfo>("/admin/knowledge/index/jobs?page=1&pageSize=20"),
        productApi<GenerationInfo>("/admin/knowledge/index/generations"),
      ]);
      knowledge.value = result.items;
      totalState.knowledge = result.total;
      indexInfo.value = jobs;
      generationInfo.value = generations;
    } else if (tab.value === "users") {
      const result = await productApi<Page<User>>(
        `/admin/users${qs(pageState.users)}`,
      );
      users.value = result.items;
      totalState.users = result.total;
    } else if (tab.value === "ai") {
      const [taskPage, stat, evaluationPage, accountPage, ledgerPage, sets, runs] =
        await Promise.all([
          productApi<Page<Task>>(
            `/admin/ai/tasks${qs(pageState.tasks, taskFilters.value)}`,
          ),
          productApi<Metrics>("/admin/ai/metrics"),
          productApi<Page<Evaluation>>(
            `/admin/ai/evaluations${qs(pageState.evaluations)}`,
          ),
          productApi<Page<Account>>(
            `/admin/ai/credit-accounts${qs(pageState.accounts)}`,
          ),
          productApi<Page<Ledger>>(
            `/admin/ai/credit-ledger${qs(pageState.ledger, ledgerFilters.value)}`,
          ),
          productApi<{ items: RagEvalSet[] }>("/admin/rag/sets"),
          productApi<{ items: RagEvalRun[] }>("/admin/rag/runs?page=1&pageSize=10"),
        ]);
      tasks.value = taskPage.items;
      totalState.tasks = taskPage.total;
      metrics.value = stat;
      evaluations.value = evaluationPage.items;
      totalState.evaluations = evaluationPage.total;
      accounts.value = accountPage.items;
      totalState.accounts = accountPage.total;
      ledger.value = ledgerPage.items;
      totalState.ledger = ledgerPage.total;
      ragSets.value = sets.items;
      ragRuns.value = runs.items;
      if (!ragSetId.value && sets.items.length) ragSetId.value = sets.items[0].id;
    } else if (tab.value === "files") {
      const [overview, releasePage] = await Promise.all([
        productApi<StorageOverview>("/admin/storage/overview"),
        productApi<{ items: AppRelease[] }>("/admin/releases"),
      ]);
      storageInfo.value = overview;
      releases.value = releasePage.items;
    } else if (tab.value === "privacy") {
      const result = await productApi<Page<PrivacyRequest>>(
        `/admin/privacy-requests${qs(pageState.privacy, { status: privacyStatus.value })}`,
      );
      privacy.value = result.items;
      totalState.privacy = result.total;
    } else if (tab.value === "audit") {
      const result = await productApi<Page<Audit>>(
        `/admin/system/audit-logs${qs(pageState.audit)}`,
      );
      audit.value = result.items;
      totalState.audit = result.total;
    } else if (tab.value === "analytics") {
      analytics.value = await productApi<Analytics>(
        `/admin/analytics?days=${analyticsDays.value}`,
      );
    } else
      settings.value = await productApi<Setting[]>("/admin/system/settings");
  } catch (error) {
    message.value = error instanceof Error ? error.message : "加载失败";
  } finally {
    loading.value = false;
  }
}
function switchTab(next: Tab) {
  tab.value = next;
  editingKnowledge.value = null;
  selectedTask.value = null;
  if (
    next === "knowledge" ||
    next === "users" ||
    next === "privacy" ||
    next === "audit"
  )
    pageState[next] = 1;
  if (next === "ai") {
    pageState.tasks = 1;
    pageState.evaluations = 1;
    pageState.accounts = 1;
    pageState.ledger = 1;
  }
  void load();
}
function changePage(key: PagedTab, delta: number) {
  const next = pageState[key] + delta;
  if (next < 1 || next > pagesOf(key)) return;
  pageState[key] = next;
  void load();
}
async function action(path: string, body?: unknown, method = "POST") {
  try {
    await productApi(path, {
      method,
      body: body ? JSON.stringify(body) : undefined,
    });
    await load();
  } catch (error) {
    message.value = error instanceof Error ? error.message : "操作失败";
  }
}
async function reindexPublished() {
  if (
    !(await confirm(
      "将重建所有已发布知识的向量索引，可能产生模型调用费用。是否继续？",
      { confirmText: "开始重建" },
    ))
  )
    return;
  try {
    const result = await productApi<{
      total: number;
      queued: number;
      indexVersion: number;
    }>("/admin/knowledge/reindex-published", { method: "POST" });
    message.value = `已加入串行索引队列：${result.queued}/${result.total} 条（当前版本 v${result.indexVersion}）。任务完成前不会改变线上索引。`;
    await load();
  } catch (error) {
    message.value = error instanceof Error ? error.message : "全量索引失败";
  }
}
function bytesLabel(value?: number) {
  const bytes = Number(value || 0);
  if (bytes >= 1024 * 1024 * 1024) return `${(bytes / 1024 / 1024 / 1024).toFixed(2)} GB`;
  if (bytes >= 1024 * 1024) return `${(bytes / 1024 / 1024).toFixed(1)} MB`;
  if (bytes >= 1024) return `${(bytes / 1024).toFixed(1)} KB`;
  return `${bytes} B`;
}
function rate(value: number | null | undefined) {
  return value == null ? "-" : `${(Number(value) * 100).toFixed(1)}%`;
}
async function toggleIndexPause() {
  if (!indexInfo.value) return;
  await action("/admin/knowledge/index/pause", {
    paused: !indexInfo.value.paused,
  });
}
async function retryIndexJob(id: number) {
  await action(`/admin/knowledge/index/jobs/${id}/retry`);
}
async function createGeneration() {
  if (
    !(await confirm(
      "将把所有已发布知识写入新的索引版本，过程中线上继续使用当前版本。是否继续？",
      { confirmText: "创建重建版本" },
    ))
  )
    return;
  try {
    const result = await productApi<{ version: number; total: number }>(
      "/admin/knowledge/index/generations",
      { method: "POST" },
    );
    message.value = `索引版本 v${result.version} 已创建，共 ${result.total} 条；完成后需手动激活。`;
    await load();
  } catch (error) {
    message.value = error instanceof Error ? error.message : "创建索引版本失败";
  }
}
async function activateGeneration(version: number) {
  if (!(await confirm(`切换线上检索到索引版本 v${version}？`, { confirmText: "激活" })))
    return;
  await action(`/admin/knowledge/index/generations/${version}/activate`);
  message.value = `索引版本 v${version} 已激活。`;
}
async function dropGeneration(version: number) {
  if (!(await confirm(`删除退役索引版本 v${version} 及其检索数据？`, { confirmText: "删除", destructive: true })))
    return;
  await action(`/admin/knowledge/index/generations/${version}`, undefined, "DELETE");
}
async function createEvalSet() {
  const name = await prompt("评估集名称", "摄影知识回归集");
  if (!name?.trim()) return;
  await action("/admin/rag/sets", { name: name.trim(), description: "管理员维护的检索回归用例" });
}
async function addEvalCase() {
  if (!ragSetId.value) return;
  const question = await prompt("检索问题", "");
  if (!question?.trim()) return;
  const keywords = await prompt("期望命中的关键词（逗号分隔）", "");
  if (!keywords?.trim()) return;
  const noAnswer = await confirm("这是应回答“资料不足”的无答案用例吗？", { confirmText: "是无答案用例" });
  await action(`/admin/rag/sets/${ragSetId.value}/cases`, {
    question: question.trim(),
    expectedKeywords: keywords.trim(),
    noAnswer,
  });
}
async function runEvaluation() {
  if (!ragSetId.value) return;
  if (
    !(await confirm(
      "评估会对每个用例调用一次真实检索与向量化，可能产生模型费用。是否继续？",
      { confirmText: "开始评估" },
    ))
  )
    return;
  try {
    const result = await productApi<{ runId: number }>("/admin/rag/runs", {
      method: "POST",
      body: JSON.stringify({ setId: ragSetId.value, k: ragK.value }),
    });
    message.value = `评估 #${result.runId} 已启动，完成后可在下方查看真实指标。`;
    await load();
  } catch (error) {
    message.value = error instanceof Error ? error.message : "评估启动失败";
  }
}
async function viewEvaluation(id: number) {
  try {
    ragRunDetail.value = await productApi<RagEvalDetail>(`/admin/rag/runs/${id}`);
  } catch (error) {
    message.value = error instanceof Error ? error.message : "评估详情读取失败";
  }
}
function pickApk(event: Event) {
  const input = event.target as HTMLInputElement;
  apkForm.file = input.files?.[0] || null;
}
async function uploadRelease() {
  if (!apkForm.file) {
    message.value = "请选择 APK 文件。";
    return;
  }
  if (!apkForm.versionName.trim() || apkForm.versionCode < 1) {
    message.value = "请填写版本名和正整数 versionCode。";
    return;
  }
  uploadingApk.value = true;
  try {
    const form = new FormData();
    form.append("versionName", apkForm.versionName.trim());
    form.append("versionCode", String(apkForm.versionCode));
    form.append("changelog", apkForm.changelog);
    form.append("file", apkForm.file);
    await productApi("/admin/releases", { method: "POST", body: form });
    message.value = "APK 已上传为草稿，核对 SHA-256 后再发布。";
    apkForm.versionName = "";
    apkForm.versionCode += 1;
    apkForm.changelog = "";
    apkForm.file = null;
    await load();
  } catch (error) {
    message.value = error instanceof Error ? error.message : "APK 上传失败";
  } finally {
    uploadingApk.value = false;
  }
}
async function publishRelease(id: number) {
  if (!(await confirm("发布后网站下载入口会立即指向该版本，旧版本自动下架。是否继续？", { confirmText: "发布" }))) return;
  await action(`/admin/releases/${id}/publish`);
}
async function retireRelease(id: number) {
  await action(`/admin/releases/${id}/retire`, { reason: "后台下架" });
}
async function retryDeletions() {
  await action("/admin/storage/deletions/retry");
  message.value = "已重置文件删除重试时间，清理任务会在下一轮执行。";
}
function applyTaskFilters() {
  pageState.tasks = 1;
  void load();
}
function applyLedgerFilters() {
  pageState.ledger = 1;
  void load();
}
async function changeUser(user: User) {
  const status = user.status === "ACTIVE" ? "DISABLED" : "ACTIVE",
    reason = await prompt("请输入操作原因", "", { placeholder: "填写操作原因" });
  if (reason)
    await action(`/admin/users/${user.id}/status`, { status, reason }, "PATCH");
}
async function decidePrivacy(
  item: PrivacyRequest,
  decision: "APPROVE" | "REJECT",
) {
  const reason = await prompt(
    decision === "APPROVE" ? "请输入通过说明" : "请输入驳回原因",
    decision === "APPROVE" ? "按用户申请处理" : "",
  );
  if (!reason?.trim()) {
    message.value = "请填写处理说明。";
    return;
  }
  try {
    await productApi(`/admin/privacy-requests/${item.id}/decide`, {
      method: "POST",
      body: JSON.stringify({ decision, reason: reason.trim() }),
    });
    message.value = decision === "APPROVE" ? "申请已处理。" : "申请已驳回。";
    await load();
  } catch (error) {
    message.value = error instanceof Error ? error.message : "处理失败";
  }
}
function applyPrivacyFilter() {
  pageState.privacy = 1;
  void load();
}
async function changeRole(user: User) {
  const role = await prompt(
      "输入角色：USER、CONTENT_ADMIN 或 ADMIN",
      user.role,
    ),
    reason = await prompt("请输入角色变更原因", "", { placeholder: "填写变更原因" });
  if (role && reason)
    await action(`/admin/users/${user.id}/role`, { role, reason }, "PATCH");
}
async function createUser() {
  if (creatingUser.value) return;
  if (
    !newUser.account.trim() ||
    !newUser.nickname.trim() ||
    newUser.password.length < 8 ||
    !newUser.reason.trim()
  ) {
    message.value = "请填写账号、昵称和至少 8 位密码，并说明创建原因。";
    return;
  }
  creatingUser.value = true;
  try {
    await productApi("/admin/users", {
      method: "POST",
      body: JSON.stringify(newUser),
    });
    message.value = "后台账号已创建，首次登录即可使用。";
    newUser.account = "";
    newUser.nickname = "";
    newUser.password = "";
    newUser.role = "USER";
    showNewUser.value = false;
    pageState.users = 1;
    await load();
  } catch (error) {
    message.value = error instanceof Error ? error.message : "创建账号失败";
  } finally {
    creatingUser.value = false;
  }
}
async function editKnowledge(item?: Knowledge) {
  try {
    editingKnowledge.value = item
      ? await productApi<KnowledgeForm>(`/admin/knowledge/${item.id}`)
      : freshKnowledge();
  } catch (error) {
    message.value = error instanceof Error ? error.message : "无法读取知识条目";
  }
}
async function saveKnowledge() {
  if (!editingKnowledge.value) return;
  try {
    const form = editingKnowledge.value;
    await productApi(
      form.id ? `/admin/knowledge/${form.id}` : "/admin/knowledge",
      { method: form.id ? "PUT" : "POST", body: JSON.stringify(form) },
    );
    editingKnowledge.value = null;
    await load();
  } catch (error) {
    message.value = error instanceof Error ? error.message : "保存失败";
  }
}
async function detail(task: Task) {
  try {
    selectedTask.value = await productApi<TaskDetail>(
      `/admin/ai/tasks/${task.id}`,
    );
  } catch (error) {
    message.value = error instanceof Error ? error.message : "无法读取任务详情";
  }
}
async function taskAction(kind: "cancel" | "retry") {
  if (!selectedTask.value) return;
  const id = selectedTask.value.id,
    reason = await prompt(
      kind === "cancel" ? "请输入取消原因" : "请输入重试原因",
    );
  if (!reason?.trim()) return;
  try {
    await productApi(`/admin/ai/tasks/${id}/${kind}`, {
      method: "POST",
      body: JSON.stringify({ reason: reason.trim() }),
    });
    await load();
    message.value =
      kind === "cancel"
        ? "任务已取消，预留额度已释放。"
        : "任务已重新排队，将重新执行。";
    selectedTask.value = await productApi<TaskDetail>(`/admin/ai/tasks/${id}`);
  } catch (error) {
    message.value = error instanceof Error ? error.message : "任务操作失败";
  }
}
onMounted(load);
</script>
<template>
  <main class="admin">
    <aside>
      <RouterLink class="brand" to="/">光迹 <small>ADMIN</small></RouterLink
      ><RouterLink to="/admin">拍法内容</RouterLink
      ><button
        v-for="item in [
          ['knowledge', '知识库'],
          ['users', '用户权限'],
          ['privacy', '隐私申请'],
          ['ai', 'AI 任务与额度'],
          ['files', '文件与 App'],
          ['audit', '审计日志'],
          ['analytics', '埋点数据'],
          ['settings', '系统配置'],
        ] as const"
        :key="item[0]"
        :class="{ active: tab === item[0] }"
        @click="switchTab(item[0])"
      >
        {{ item[1] }}
      </button>
    </aside>
    <section>
      <header>
        <div>
          <p class="eyebrow">MANAGEMENT</p>
          <h1>
            {{
              {
                knowledge: "知识库",
                users: "用户权限",
                privacy: "隐私申请",
                ai: "AI 任务与额度",
                files: "文件与 App",
                audit: "审计日志",
                analytics: "埋点数据",
                settings: "系统配置",
              }[tab]
            }}
          </h1>
        </div>
        <button
          v-if="tab === 'knowledge' && !editingKnowledge"
          class="primary-button"
          @click="reindexPublished"
        >
          重建已发布索引
        </button>
        <button
          v-if="tab === 'knowledge' && !editingKnowledge"
          class="primary-button"
          @click="editingKnowledge = freshKnowledge()"
        >
          新建知识
        </button>
        <button
          v-if="tab === 'users' && !showNewUser"
          class="primary-button"
          @click="showNewUser = true"
        >
          新建后台账号
        </button>
      </header>
      <p v-if="message" class="form-message">{{ message }}</p>
      <p v-if="loading" class="card-meta">正在加载…</p>
      <template v-else
        ><div v-if="tab === 'knowledge'" class="list">
          <article v-if="indexInfo" class="admin-card">
            <h2>
              索引队列
              <small>
                线上版本 v{{ indexInfo.activeVersion }} ·
                {{ indexInfo.paused ? "已暂停" : "串行运行中" }}
              </small>
            </h2>
            <p class="card-meta">
              排队 {{ indexInfo.stats.QUEUED || 0 }} · 运行
              {{ indexInfo.stats.RUNNING || 0 }} · 成功
              {{ indexInfo.stats.SUCCEEDED || 0 }} · 部分失败
              {{ indexInfo.stats.PARTIAL || 0 }} · 失败
              {{ indexInfo.stats.FAILED || 0 }}
            </p>
            <button class="secondary-button" @click="toggleIndexPause">
              {{ indexInfo.paused ? "恢复索引队列" : "暂停索引队列" }}
            </button>
            <button class="secondary-button" @click="createGeneration">
              创建重建版本
            </button>
            <div
              v-for="g in generationInfo?.items || []"
              :key="g.version"
              class="admin-card"
            >
              <b>版本 v{{ g.version }}</b>
              <span class="card-meta">
                {{ g.status }} · 成功 {{ g.succeededEntries }}/{{
                  g.totalEntries
                }}
                · 失败 {{ g.failedEntries }} · {{ g.createdAt }}
              </span>
              <button
                v-if="g.status === 'READY'"
                class="primary-button"
                @click="activateGeneration(g.version)"
              >
                验证后激活
              </button>
              <button
                v-if="g.status === 'RETIRED' || g.status === 'READY'"
                class="remove-button"
                @click="dropGeneration(g.version)"
              >
                {{ g.status === "READY" ? "丢弃未激活版本" : "删除退役版本" }}
              </button>
            </div>
            <div
              v-for="job in indexInfo.items"
              :key="job.id"
              class="index-job"
            >
              <p>
                #{{ job.id }} · {{ job.title || `条目 ${job.entryId}` }} ·
                {{ job.action }} · {{ job.targets }} · {{ job.status }} ·
                v{{ job.indexVersion }}
              </p>
              <p class="card-meta">
                向量 {{ job.vectorStatus }} · 关键词 {{ job.esStatus }} · 片段
                {{ job.segments }} · 尝试 {{ job.attempts }}
              </p>
              <p v-if="job.vectorError || job.esError" class="form-message">
                {{ job.vectorError || job.esError }}
              </p>
              <button
                v-if="['FAILED', 'PARTIAL', 'CANCELLED'].includes(job.status)"
                class="text-button"
                @click="retryIndexJob(job.id)"
              >
                只重试失败的一路
              </button>
            </div>
          </article>
          <article v-if="editingKnowledge" class="admin-card">
            <label>标题<input v-model="editingKnowledge.title" /></label
            ><label>分类<input v-model="editingKnowledge.category" /></label
            ><label>摘要<textarea v-model="editingKnowledge.summary" /></label
            ><label>正文<textarea v-model="editingKnowledge.content" /></label
            ><label
              >来源名称<input v-model="editingKnowledge.sourceName" /></label
            ><label
              >来源链接<input v-model="editingKnowledge.sourceUrl" /></label
            ><label>作者<input v-model="editingKnowledge.author" /></label
            ><label
              >许可依据<input v-model="editingKnowledge.licenseNote" /></label
            ><button class="primary-button" @click="saveKnowledge">
              保存草稿</button
            ><button class="text-button" @click="editingKnowledge = null">
              取消
            </button>
          </article>
          <article v-for="x in knowledge" :key="x.id" class="admin-card">
            <p class="card-meta">
              {{ x.category }} · v{{ x.version }} · {{ x.status }} · 索引：{{
                x.indexStatus
              }}
            </p>
            <h2>{{ x.title }}</h2>
            <RouterLink
              class="text-button"
              :to="`/admin/knowledge/${x.id}/preview`"
              >预览与素材</RouterLink
            ><button class="text-button" @click="editKnowledge(x)">编辑</button
            ><button
              v-if="x.status === 'DRAFT'"
              class="text-button"
              @click="
                action(`/admin/knowledge/${x.id}/publish`, {
                  reason: '后台发布',
                })
              "
            >
              发布</button
            ><button
              v-if="x.status === 'PUBLISHED'"
              class="text-button"
              @click="action(`/admin/knowledge/${x.id}/index`)"
            >
              建立索引</button
            ><button
              v-if="x.status === 'PUBLISHED'"
              class="remove-button"
              @click="
                action(`/admin/knowledge/${x.id}/archive`, {
                  reason: '后台归档',
                })
              "
            >
              归档
            </button>
          </article>
          <nav v-if="pagesOf('knowledge') > 1" class="pager">
            <button
              class="text-button"
              :disabled="pageState.knowledge === 1"
              @click="changePage('knowledge', -1)"
            >
              上一页</button
            ><span class="card-meta"
              >第 {{ pageState.knowledge }} / {{ pagesOf("knowledge") }} 页（共
              {{ totalState.knowledge }} 条）</span
            ><button
              class="text-button"
              :disabled="pageState.knowledge >= pagesOf('knowledge')"
              @click="changePage('knowledge', 1)"
            >
              下一页
            </button>
          </nav>
        </div>
        <div v-else-if="tab === 'users'" class="list">
          <article v-if="showNewUser" class="admin-card">
            <h2>新建后台账号</h2>
            <div class="form-grid">
              <label
                >登录账号<input
                  v-model="newUser.account"
                  maxlength="190"
                  placeholder="4 位以上字母、数字或 . _ @ -" /></label
              ><label
                >昵称<input v-model="newUser.nickname" maxlength="80" /></label
              ><label
                >初始密码<input
                  v-model="newUser.password"
                  type="password"
                  maxlength="128"
                  placeholder="至少 8 位" /></label
              ><label
                >角色<select v-model="newUser.role">
                  <option value="USER">USER</option>
                  <option value="CONTENT_ADMIN">CONTENT_ADMIN</option>
                  <option value="ADMIN">ADMIN</option>
                </select></label
              >
            </div>
            <label
              >创建原因<input
                v-model="newUser.reason"
                maxlength="1000" /></label
            ><button
              class="primary-button"
              :disabled="creatingUser"
              @click="createUser"
            >
              {{ creatingUser ? "创建中…" : "创建账号" }}</button
            ><button class="text-button" @click="showNewUser = false">
              取消
            </button>
          </article>
          <article v-for="x in users" :key="x.id" class="admin-card">
            <h2>
              {{ x.nickname }} <small>{{ x.account }}</small>
            </h2>
            <p>{{ x.role }} · {{ x.status }}</p>
            <button class="text-button" @click="changeRole(x)">
              变更后台角色</button
            ><button class="text-button" @click="changeUser(x)">
              {{ x.status === "ACTIVE" ? "停用" : "恢复" }}
            </button>
          </article>
          <nav v-if="pagesOf('users') > 1" class="pager">
            <button
              class="text-button"
              :disabled="pageState.users === 1"
              @click="changePage('users', -1)"
            >
              上一页</button
            ><span class="card-meta"
              >第 {{ pageState.users }} / {{ pagesOf("users") }} 页（共
              {{ totalState.users }} 个账号）</span
            ><button
              class="text-button"
              :disabled="pageState.users >= pagesOf('users')"
              @click="changePage('users', 1)"
            >
              下一页
            </button>
          </nav>
        </div>
        <div v-else-if="tab === 'ai'" class="list">
          <section v-if="metrics" class="form-grid">
            <article class="admin-card">
              <b>评测样本 {{ metrics.evaluation.sampleSize }}</b>
              <p>
                相关性 {{ Number(metrics.evaluation.relevance).toFixed(2) }} ·
                可执行性
                {{ Number(metrics.evaluation.executable).toFixed(2) }} · 引用
                {{ Number(metrics.evaluation.citation).toFixed(2) }}
              </p>
            </article>
            <article class="admin-card">
              <b>模型调用 {{ metrics.usage.sampleSize }}</b>
              <p>
                输入 {{ Number(metrics.usage.promptTokens).toLocaleString() }} ·
                输出 {{ Number(metrics.usage.completionTokens).toLocaleString() }} ·
                总计 {{ Number(metrics.usage.totalTokens).toLocaleString() }} tokens
              </p>
              <p>
                预估成本 ¥{{ (Number(metrics.usage.estimatedCostMicros) / 1000000).toFixed(4) }} ·
                模型耗时 {{ Number(metrics.usage.providerLatencyMs).toFixed(0) }}ms
              </p>
            </article>
            <article class="admin-card">
              <b>任务 {{ metrics.tasks.taskCount }}</b>
              <p>
                失败率
                {{ (Number(metrics.tasks.failureRate) * 100).toFixed(1) }}% ·
                重试 {{ Number(metrics.tasks.retryRate).toFixed(2) }} ·
                {{ Number(metrics.tasks.durationMs).toFixed(0) }}ms
              </p>
            </article>
            <article v-if="metrics.rag" class="admin-card">
              <b>RAG 健康度 {{ metrics.rag.sampleSize }} 个任务</b>
              <p>
                检索成功率 {{ rate(metrics.rag.retrievalSuccessRate) }} · 资料不足率
                {{ rate(metrics.rag.insufficientRate) }}
              </p>
              <p>
                引用有效 {{ rate(metrics.rag.citationValidRate) }} · 契约有效
                {{ rate(metrics.rag.contractValidRate) }} · trace 覆盖
                {{ rate(metrics.rag.traceCoverage) }}
              </p>
            </article>
          </section>
          <article class="admin-card">
            <h2>
              任务筛选 <small>共 {{ taskCount }} 条</small>
            </h2>
            <div class="form-grid">
              <label
                >状态<select v-model="taskFilters.status">
                  <option value="">全部</option>
                  <option>QUEUED</option>
                  <option>RUNNING</option>
                  <option>SUCCEEDED</option>
                  <option>FAILED</option>
                  <option>TIMEOUT</option>
                  <option>CANCELLED</option>
                </select></label
              ><label
                >类型<select v-model="taskFilters.kind">
                  <option value="">全部</option>
                  <option
                    v-for="kind in ['METHOD_COMPOSE', 'METHOD_REVISE', 'COMPOSITION']"
                    :key="kind"
                  >
                    {{ kind }}
                  </option>
                </select></label
              ><label
                >用户 ID<input v-model="taskFilters.userId" inputmode="numeric"
              /></label>
            </div>
            <button class="primary-button" @click="applyTaskFilters">
              应用筛选
            </button>
          </article>
          <article v-for="x in tasks" :key="x.id" class="admin-card">
            <h2>#{{ x.id }} · {{ x.kind }}</h2>
            <p>
              {{ x.account }} · {{ x.status }} · 重试 {{ x.retryCount || 0 }} 次
              · {{ x.createdAt }}
            </p>
            <button class="text-button" @click="detail(x)">查看任务详情</button>
          </article>
          <nav v-if="pagesOf('tasks') > 1" class="pager">
            <button
              class="text-button"
              :disabled="pageState.tasks === 1"
              @click="changePage('tasks', -1)"
            >
              上一页</button
            ><span class="card-meta"
              >第 {{ pageState.tasks }} / {{ pagesOf("tasks") }} 页</span
            ><button
              class="text-button"
              :disabled="pageState.tasks >= pagesOf('tasks')"
              @click="changePage('tasks', 1)"
            >
              下一页
            </button>
          </nav>
          <article v-if="selectedTask" class="admin-card">
            <h2>任务 #{{ selectedTask.id }} 详情</h2>
            <p>
              {{ selectedTask.account }} · {{ selectedTask.kind }} ·
              {{ selectedTask.status }} · 幂等键：{{
                selectedTask.idempotencyKey || "-"
              }}
            </p>
            <p>
              场景：{{ selectedTask.scene || "-" }} · 风格：{{
                selectedTask.style || "-"
              }}
              · 设备：{{ selectedTask.device || "-" }}
            </p>
            <dl class="trace-grid">
              <div>
                <dt>traceId</dt>
                <dd>{{ selectedTask.traceId || "未记录" }}</dd>
              </div>
              <div>
                <dt>提示词版本</dt>
                <dd>{{ selectedTask.promptVersion || "未记录" }}</dd>
              </div>
              <div>
                <dt>索引版本</dt>
                <dd>v{{ selectedTask.indexVersion ?? 0 }}</dd>
              </div>
              <div>
                <dt>检索</dt>
                <dd>{{ selectedTask.retrievalStatus || "-" }}</dd>
              </div>
              <div>
                <dt>引用校验</dt>
                <dd>{{ selectedTask.citationStatus || "-" }}</dd>
              </div>
              <div>
                <dt>JSON 契约</dt>
                <dd>{{ selectedTask.contractStatus || "-" }}</dd>
              </div>
            </dl>
            <p v-if="selectedTask.retrievalDetail" class="card-meta">
              {{ selectedTask.retrievalDetail }}
            </p>
            <p v-if="selectedTask.errorMessage" class="form-message">
              错误：{{ selectedTask.errorMessage }}
            </p>
            <details v-if="selectedTask.resultText">
              <summary>任务结果</summary>
              <p class="prewrap">{{ selectedTask.resultText }}</p>
            </details>
            <p>
              <b>知识引用：</b
              ><span v-if="!selectedTask.references?.length">无</span
              ><span v-for="r in selectedTask.references" :key="r.knowledgeId"
                >《{{ r.title }}》v{{ r.knowledgeVersion }}　</span
              >
            </p>
            <details v-if="selectedTask.retrievals?.length">
              <summary>
                召回明细（{{ selectedTask.retrievals.length }} 条；RRF
                融合分不是置信度）
              </summary>
              <p
                v-for="r in selectedTask.retrievals"
                :key="`${r.knowledgeId}-${r.rank}`"
              >
                #{{ r.rank }} 《{{ r.title }}》v{{ r.knowledgeVersion }} · 融合
                {{ Number(r.fusionScore ?? 0).toFixed(4) }}
                <template v-if="r.vectorRank"> · 向量 #{{ r.vectorRank }}</template>
                <template v-if="r.esRank"> · 关键词 #{{ r.esRank }}</template>
                <template v-if="r.rerankScore !== undefined && r.rerankScore !== null">
                  · 重排 {{ Number(r.rerankScore).toFixed(3) }}</template
                >
                <template v-if="r.degraded"> · {{ r.degraded }}</template>
              </p>
            </details>
            <details v-if="selectedTask.stages?.length">
              <summary>执行阶段（{{ selectedTask.stages.length }}）</summary>
              <p v-for="(s, index) in selectedTask.stages" :key="index">
                <b>{{ s.stage }}</b> · {{ s.detail || "-" }} · {{ s.createdAt }}
              </p>
            </details>
            <p v-if="selectedTask.imageHash" class="card-meta">
              该任务包含用户上传的图片，无法重试，请让用户重新提交。
            </p>
            <button
              v-if="['QUEUED', 'RUNNING'].includes(selectedTask.status)"
              class="remove-button"
              @click="taskAction('cancel')"
            >
              取消任务</button
            ><button
              v-if="
                ['FAILED', 'TIMEOUT', 'CANCELLED'].includes(
                  selectedTask.status,
                ) && !selectedTask.imageHash
              "
              class="secondary-button"
              @click="taskAction('retry')"
            >
              重试任务
            </button>
          </article>
          <article class="admin-card">
            <h2>额度账户</h2>
            <p v-for="x in accounts" :key="x.userId">
              {{ x.account }}（#{{ x.userId }}）：可用 {{ x.available }}，预留
              {{ x.reserved }}
              <button
                class="text-button"
                @click="
                  ledgerFilters.userId = String(x.userId);
                  applyLedgerFilters();
                "
              >
                查看流水
              </button>
            </p>
            <nav v-if="pagesOf('accounts') > 1" class="pager">
              <button
                class="text-button"
                :disabled="pageState.accounts === 1"
                @click="changePage('accounts', -1)"
              >
                上一页</button
              ><span class="card-meta"
                >第 {{ pageState.accounts }} /
                {{ pagesOf("accounts") }} 页</span
              ><button
                class="text-button"
                :disabled="pageState.accounts >= pagesOf('accounts')"
                @click="changePage('accounts', 1)"
              >
                下一页
              </button>
            </nav>
          </article>
          <article class="admin-card">
            <h2>用量流水</h2>
            <div class="form-grid">
              <label
                >用户 ID<input
                  v-model="ledgerFilters.userId"
                  inputmode="numeric" /></label
              ><label
                >类型<select v-model="ledgerFilters.eventType">
                  <option value="">全部</option>
                  <option
                    v-for="x in [
                      'INITIAL_GRANT',
                      'PURCHASE',
                      'REFUND',
                      'RESERVE',
                      'CONSUME',
                      'RELEASE',
                    ]"
                    :key="x"
                  >
                    {{ x }}
                  </option>
                </select></label
              >
            </div>
            <button class="primary-button" @click="applyLedgerFilters">
              筛选流水
            </button>
            <p v-for="x in ledger" :key="x.id">
              #{{ x.id }} · {{ x.account }} · {{ x.eventType }} · 可用
              {{ x.availableDelta }} / 预留 {{ x.reservedDelta }} ·
              {{ x.referenceKey }} · {{ x.createdAt }}
            </p>
            <nav v-if="pagesOf('ledger') > 1" class="pager">
              <button
                class="text-button"
                :disabled="pageState.ledger === 1"
                @click="changePage('ledger', -1)"
              >
                上一页</button
              ><span class="card-meta"
                >第 {{ pageState.ledger }} / {{ pagesOf("ledger") }} 页（共
                {{ totalState.ledger }} 条）</span
              ><button
                class="text-button"
                :disabled="pageState.ledger >= pagesOf('ledger')"
                @click="changePage('ledger', 1)"
              >
                下一页
              </button>
            </nav>
          </article>
          <article class="admin-card">
            <h2>
              RAG 检索评估
              <small>指标来自真实检索结果，不使用模型自评分</small>
            </h2>
            <div class="form-grid">
              <label
                >评估集<select v-model.number="ragSetId">
                  <option
                    v-for="x in ragSets"
                    :key="x.id"
                    :value="x.id"
                  >
                    {{ x.name }}（{{ x.caseCount }} 用例）
                  </option>
                </select></label
              ><label
                >K<input
                  v-model.number="ragK"
                  inputmode="numeric"
                  min="1"
                  max="20" /></label>
            </div>
            <button class="secondary-button" @click="createEvalSet">
              新建评估集</button
            ><button
              class="secondary-button"
              :disabled="!ragSetId"
              @click="addEvalCase"
            >
              添加用例</button
            ><button
              class="primary-button"
              :disabled="!ragSetId"
              @click="runEvaluation"
            >
              启动评估
            </button>
            <p class="card-meta">
              Recall@K 与 MRR 只统计可回答用例；引用有效率要求命中材料全部为已发布；无答案用例检查是否明确说明资料不足；降级次数记录单路检索失败的用例。
            </p>
            <p v-if="!ragRuns.length" class="empty-state">
              还没有评估记录。先添加用例，再启动一次评估。
            </p>
            <div v-for="x in ragRuns" :key="x.id" class="index-job">
              <p>
                #{{ x.id }} · {{ x.name }} · {{ x.status }} · K={{ x.kValue }} ·
                索引 v{{ x.indexVersion }} · {{ x.caseCount }} 用例 ·
                {{ x.createdAt }}
              </p>
              <p class="card-meta">
                Recall@K
                {{ x.recallAtK == null ? "-" : Number(x.recallAtK).toFixed(3) }} ·
                MRR {{ x.mrr == null ? "-" : Number(x.mrr).toFixed(3) }} ·
                无答案处理
                {{
                  x.noAnswerRate == null
                    ? "-"
                    : `${(Number(x.noAnswerRate) * 100).toFixed(1)}%`
                }}
                · 引用材料有效
                {{
                  x.citationValidRate == null
                    ? "-"
                    : `${(Number(x.citationValidRate) * 100).toFixed(1)}%`
                }}
                · 降级 {{ x.degradedCount }} · 平均
                {{ Number(x.avgLatencyMs || 0).toFixed(0) }}ms
              </p>
              <p v-if="x.note" class="card-meta">{{ x.note }}</p>
              <button class="text-button" @click="viewEvaluation(x.id)">
                查看用例明细
              </button>
            </div>
            <div v-if="ragRunDetail" class="index-job">
              <h3>评估 #{{ ragRunDetail.run.id }} 用例明细</h3>
              <p
                v-for="c in ragRunDetail.items"
                :key="c.id"
                class="eval-case"
              >
                <b>{{ c.noAnswer ? "无答案" : "可回答" }}</b> · {{ c.question }}
                · {{ c.hit ? "命中" : "未命中" }} · RR
                {{ Number(c.reciprocalRank || 0).toFixed(3) }}
                <template v-if="c.noAnswer">
                  · 资料不足处理
                  {{ c.noAnswerHandled ? "正确" : "未说明" }}</template
                >
                <template v-if="c.error"> · 错误：{{ c.error }}</template>
                <span class="card-meta"
                  >（{{ c.latencyMs || 0 }}ms）{{
                    c.retrievedDocuments || "无召回"
                  }}</span
                >
              </p>
              <button class="text-button" @click="ragRunDetail = null">
                收起明细
              </button>
            </div>
          </article>
          <h2>最新评测</h2>
          <article v-for="x in evaluations" :key="x.id" class="admin-card">
            <p>
              #{{ x.taskId }} · {{ x.account }} · 相关
              {{ x.relevance || "-" }} / 可执行 {{ x.executable || "-" }} / 引用
              {{ x.citation || "-" }}
            </p>
            <p v-if="x.notes">{{ x.notes }}</p>
          </article>
          <nav v-if="pagesOf('evaluations') > 1" class="pager">
            <button
              class="text-button"
              :disabled="pageState.evaluations === 1"
              @click="changePage('evaluations', -1)"
            >
              上一页</button
            ><span class="card-meta"
              >第 {{ pageState.evaluations }} /
              {{ pagesOf("evaluations") }} 页</span
            ><button
              class="text-button"
              :disabled="pageState.evaluations >= pagesOf('evaluations')"
              @click="changePage('evaluations', 1)"
            >
              下一页
            </button>
          </nav>
        </div>
        <div v-else-if="tab === 'privacy'" class="list">
          <article class="admin-card">
            <h2>注销与导出申请</h2>
            <label
              >状态<select v-model="privacyStatus" @change="applyPrivacyFilter">
                <option value="">全部</option>
                <option value="PENDING">待处理</option>
                <option value="COMPLETED">已完成</option>
                <option value="REJECTED">已驳回</option>
              </select></label
            >
            <p class="card-meta">
              通过注销申请会停用账号并撤销全部会话；用户数据按隐私政策保留，不做物理删除。
            </p>
          </article>
          <article v-for="x in privacy" :key="x.id" class="admin-card">
            <p class="card-meta">
              #{{ x.id }} ·
              {{ x.requestType === "DELETE" ? "账号注销" : "数据导出" }} ·
              {{ x.status }} · {{ x.createdAt }}
            </p>
            <h2>
              {{ x.nickname }} <small>{{ x.account }}</small>
            </h2>
            <p v-if="x.details">{{ x.details }}</p>
            <p v-if="x.resolution" class="card-meta">
              处理说明：{{ x.resolution }}
            </p>
            <button
              v-if="x.status === 'PENDING'"
              class="primary-button"
              @click="decidePrivacy(x, 'APPROVE')"
            >
              {{
                x.requestType === "DELETE" ? "通过并停用账号" : "标记已处理"
              }}</button
            ><button
              v-if="x.status === 'PENDING'"
              class="remove-button"
              @click="decidePrivacy(x, 'REJECT')"
            >
              驳回申请
            </button>
          </article>
          <p v-if="!privacy.length" class="empty-state">暂无相关申请。</p>
          <nav v-if="pagesOf('privacy') > 1" class="pager">
            <button
              class="text-button"
              :disabled="pageState.privacy === 1"
              @click="changePage('privacy', -1)"
            >
              上一页</button
            ><span class="card-meta"
              >第 {{ pageState.privacy }} / {{ pagesOf("privacy") }} 页（共
              {{ totalState.privacy }} 条）</span
            ><button
              class="text-button"
              :disabled="pageState.privacy >= pagesOf('privacy')"
              @click="changePage('privacy', 1)"
            >
              下一页
            </button>
          </nav>
        </div>
        <div v-else-if="tab === 'audit'" class="list">
          <article v-for="x in audit" :key="x.id" class="admin-card">
            <h2>{{ x.action }}</h2>
            <p>
              {{ x.account }} · {{ x.targetType }} #{{ x.targetId }} ·
              {{ x.createdAt }}
            </p>
            <p v-if="x.reason">{{ x.reason }}</p>
          </article>
          <nav v-if="pagesOf('audit') > 1" class="pager">
            <button
              class="text-button"
              :disabled="pageState.audit === 1"
              @click="changePage('audit', -1)"
            >
              上一页</button
            ><span class="card-meta"
              >第 {{ pageState.audit }} / {{ pagesOf("audit") }} 页（共
              {{ totalState.audit }} 条）</span
            ><button
              class="text-button"
              :disabled="pageState.audit >= pagesOf('audit')"
              @click="changePage('audit', 1)"
            >
              下一页
            </button>
          </nav>
        </div>
        <div v-else-if="tab === 'analytics'" class="list">
          <article class="admin-card">
            <h2>埋点概览</h2>
            <label
              >统计区间<select v-model.number="analyticsDays" @change="load">
                <option :value="1">近 1 天</option>
                <option :value="7">近 7 天</option>
                <option :value="30">近 30 天</option>
                <option :value="90">近 90 天</option>
              </select></label
            >
            <p>
              总事件 {{ analytics?.totalEvents || 0 }} · 去重用户
              {{ analytics?.totalUsers || 0 }}
            </p>
            <p v-if="!analytics?.items.length" class="empty-state">
              该区间还没有埋点数据。
            </p>
            <p v-for="x in analytics?.items || []" :key="x.eventName">
              {{ x.eventName }} · {{ x.eventCount }} 次 ·
              {{ x.userCount }} 位用户
            </p>
          </article>
          <article
            v-if="analytics && analytics.daily.length"
            class="admin-card"
          >
            <h2>按天趋势</h2>
            <p v-for="x in analytics.daily" :key="String(x.day)">
              {{ x.day }}：{{ x.eventCount }} 次
            </p>
          </article>
        </div>
        <div v-else-if="tab === 'files'" class="list">
          <section v-if="storageInfo" class="form-grid">
            <article class="admin-card">
              <b>文件存储总览</b>
              <p>
                留存文件 {{ bytesLabel(storageInfo.totalBytes) }} · APK
                {{ bytesLabel(storageInfo.apkBytes) }}
              </p>
              <p class="card-meta">
                APK 目录 {{ storageInfo.apkDirectory }} · 可用
                {{ bytesLabel(storageInfo.apkUsableBytes) }} / 共
                {{ bytesLabel(storageInfo.apkTotalBytes) }}
              </p>
            </article>
            <article class="admin-card">
              <b>待清理删除任务 {{ storageInfo.deletionQueue.pending }}</b>
              <p class="card-meta">
                已重试 {{ storageInfo.deletionQueue.retried }} 个 ·
                {{ storageInfo.deletionQueue.lastError || "无错误" }}
              </p>
              <button class="secondary-button" @click="retryDeletions">
                重置失败删除任务
              </button>
            </article>
          </section>
          <article v-if="storageInfo" class="admin-card">
            <h2>文件用途</h2>
            <p v-for="x in storageInfo.byPurpose" :key="x.purpose">
              {{ x.purpose }} · {{ x.files }} 个 · {{ bytesLabel(x.bytes) }}
            </p>
            <p v-if="!storageInfo.byPurpose.length" class="empty-state">
              暂无留存文件。
            </p>
          </article>
          <article v-if="storageInfo" class="admin-card">
            <h2>占用最多的用户</h2>
            <p v-for="x in storageInfo.topUsers" :key="x.ownerId">
              {{ x.account || `#${x.ownerId}` }} · {{ x.files }} 个 ·
              {{ bytesLabel(x.bytes) }}
            </p>
            <p v-if="!storageInfo.topUsers.length" class="empty-state">
              暂无用户文件。
            </p>
          </article>
          <article class="admin-card">
            <h2>上传 Android APK</h2>
            <div class="form-grid">
              <label
                >版本名<input
                  v-model="apkForm.versionName"
                  maxlength="40"
                  placeholder="例如 1.0.0" /></label
              ><label
                >versionCode<input
                  v-model.number="apkForm.versionCode"
                  inputmode="numeric"
                  min="1"
              /></label>
            </div>
            <label
              >更新说明<textarea
                v-model="apkForm.changelog"
                maxlength="2000"
            /></label>
            <label
              >APK 文件<input
                type="file"
                accept=".apk,application/vnd.android.package-archive"
                @change="pickApk"
            /></label>
            <p v-if="apkForm.file" class="card-meta">
              已选择 {{ apkForm.file.name }} · {{ bytesLabel(apkForm.file.size) }}
            </p>
            <button
              class="primary-button"
              :disabled="uploadingApk"
              @click="uploadRelease"
            >
              {{ uploadingApk ? "上传中…" : "上传为草稿" }}
            </button>
            <p class="card-meta">
              上传后为草稿，网站不可见；核对 SHA-256 后再手动发布。服务端通过
              APK_MAX_BYTES 限制文件大小。
            </p>
          </article>
          <article class="admin-card">
            <h2>版本列表</h2>
            <p v-if="!releases.length" class="empty-state">
              还没有 APK 版本。发布后网站会展示下载入口。
            </p>
            <div v-for="x in releases" :key="x.id" class="index-job">
              <p>
                <b>{{ x.versionName }}</b>（{{ x.versionCode }}）· {{ x.status }}
                · {{ bytesLabel(x.sizeBytes) }} · {{ x.fileName }}
                <template v-if="x.publishedAt"> · 发布于 {{ x.publishedAt }}</template>
              </p>
              <p class="card-meta sha">SHA-256 {{ x.sha256 }}</p>
              <p v-if="x.changelog" class="card-meta">{{ x.changelog }}</p>
              <button
                v-if="x.status !== 'PUBLISHED'"
                class="primary-button"
                :disabled="x.status === 'RETIRED'"
                @click="publishRelease(x.id)"
              >
                发布</button
              ><button
                v-if="x.status === 'PUBLISHED'"
                class="remove-button"
                @click="retireRelease(x.id)"
              >
                下架
              </button>
            </div>
          </article>
        </div>
        <div v-else class="list">
          <article v-for="x in settings" :key="x.key" class="admin-card">
            <label
              >{{ x.key }}<input v-model="x.value" inputmode="numeric" /></label
            ><button
              class="text-button"
              @click="
                action(
                  '/admin/system/settings',
                  { key: x.key, value: x.value },
                  'PUT',
                )
              "
            >
              保存
            </button>
          </article>
          <p v-if="!settings.length" class="empty-state">暂无配置项。</p>
        </div></template
      >
    </section>
  </main>
</template>
<style scoped>
.index-job { border-top: 1px solid var(--line); padding: 0.7rem 0; }
.index-job h3 { margin: 0.2rem 0 0.5rem; font-size: 1rem; }
.index-job p { margin: 0.2rem 0; }
.trace-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(150px, 1fr));
  gap: 0.5rem 1rem;
  margin: 0.7rem 0;
}
.trace-grid dt {
  color: #8a8a80;
  font-size: 0.72rem;
  letter-spacing: 0.08em;
  text-transform: uppercase;
}
.trace-grid dd { margin: 0.1rem 0 0; word-break: break-all; }
.sha { word-break: break-all; }
.eval-case { line-height: 1.7; }
details summary { cursor: pointer; margin: 0.5rem 0; }
</style>
