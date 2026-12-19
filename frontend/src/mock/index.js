import dayjs from 'dayjs'
import { planSchedule, plannedFinish } from '../utils/schedule'
import { normalizeModuleType, normalizeMoldStatus, normalizeProcessStatus } from '../utils/format'

const STORAGE_KEY = 'mold_lean_mock_v3'

const now = Date.now()
const hour = 3600 * 1000
const day = 24 * hour

function createSeedState() {
  return {
    nextId: {
      mold: 6,
      process: 17,
      blueprint: 8,
      material: 9,
      transaction: 7,
      trial: 5,
      user: 3
    },
    users: [
      { id: 1, username: 'admin', password: 'admin123', fullName: '系统管理员', role: 'ADMIN' },
      { id: 2, username: 'operator', password: 'operator123', fullName: '车间操作员', role: 'OPERATOR' }
    ],
    molds: [
      {
        id: 1,
        moldCode: 'MD-2026-001',
        customerName: '比亚迪汽车零部件',
        productName: '新能源电池盒下壳体',
        moldType: '注塑模',
        cavityCount: '1出2',
        manager: '陈工',
        dueDate: now + 2 * day, // 临期预警
        budgetCost: 28000,
        priority: 1,
        status: 'PROCESSING',
        progress: 50,
        orderTime: now - 10 * day,
        startProductionTime: now - 8 * day,
        completionTime: null
      },
      {
        id: 2,
        moldCode: 'MD-2026-002',
        customerName: '美的智能家电',
        productName: '空调风道导流罩',
        moldType: '注塑模',
        cavityCount: '1出4',
        manager: '林工',
        dueDate: now + 10 * day,
        budgetCost: 19500,
        priority: 2,
        status: 'COMPLETED',
        progress: 100,
        orderTime: now - 18 * day,
        startProductionTime: now - 16 * day,
        completionTime: now - 2 * day
      },
      {
        id: 3,
        moldCode: 'MD-2026-003',
        customerName: '立讯精密',
        productName: 'Type-C 高精连接器壳',
        moldType: '冲压模',
        cavityCount: '1出8',
        manager: '陈工',
        dueDate: now + 9 * day,
        budgetCost: 15000,
        priority: 3,
        status: 'PENDING',
        progress: 0,
        orderTime: now - 2 * day,
        startProductionTime: null,
        completionTime: null
      },
      {
        id: 4,
        moldCode: 'MD-2026-004',
        customerName: '宁德时代配套',
        productName: '储能箱散热端盖',
        moldType: '压铸模',
        cavityCount: '1出1',
        manager: '周工',
        dueDate: now - 2 * day, // 已逾期
        budgetCost: 34000,
        priority: 1,
        status: 'PROCESSING',
        progress: 67,
        orderTime: now - 16 * day,
        startProductionTime: now - 14 * day,
        completionTime: null
      },
      {
        id: 5,
        moldCode: 'MD-2026-005',
        customerName: '海尔智家',
        productName: '滚筒洗衣机视窗外框',
        moldType: '注塑模',
        cavityCount: '1出1',
        manager: '林工',
        dueDate: now - 1 * day,
        budgetCost: 22000,
        priority: 4,
        status: 'COMPLETED',
        progress: 100,
        orderTime: now - 20 * day,
        startProductionTime: now - 18 * day,
        completionTime: now - 4 * day
      }
    ],
    processes: [
      {
        id: 1, moldId: 1, moldCode: 'MD-2026-001', name: '模架开料与粗铣', moduleType: 'FRAME',
        operator: '张三', machineCode: 'CNC-01', plannedHours: 14, actualHours: 13.5,
        plannedStart: now - 8 * day, plannedEnd: now - 6 * day,
        status: 'COMPLETED', startTime: now - 8 * day, pausedAt: null, endTime: now - 6 * day,
        accumulatedMinutes: 810, exceptionNote: null
      },
      {
        id: 2, moldId: 1, moldCode: 'MD-2026-001', name: '模架精加工与钻孔', moduleType: 'FRAME',
        operator: '李四', machineCode: 'CNC-02', plannedHours: 16, actualHours: 17.2,
        plannedStart: now - 6 * day, plannedEnd: now - 4 * day,
        status: 'COMPLETED', startTime: now - 6 * day, pausedAt: null, endTime: now - 4 * day,
        accumulatedMinutes: 1032, exceptionNote: null
      },
      {
        id: 3, moldId: 1, moldCode: 'MD-2026-001', name: '型芯型腔 CNC 精雕', moduleType: 'MAIN_PARTS',
        operator: '王五', machineCode: 'CNC-01', plannedHours: 22, actualHours: 21.0,
        plannedStart: now - 4 * day, plannedEnd: now - 2 * day,
        status: 'COMPLETED', startTime: now - 4 * day, pausedAt: null, endTime: now - 2 * day,
        accumulatedMinutes: 1260, exceptionNote: null
      },
      {
        id: 4, moldId: 1, moldCode: 'MD-2026-001', name: '深筋位电火花 EDM', moduleType: 'MAIN_PARTS',
        operator: '赵六', machineCode: 'EDM-01', plannedHours: 18, actualHours: 9.5,
        plannedStart: now - 2 * day, plannedEnd: now + 1 * day,
        status: 'PROCESSING', startTime: now - 10 * hour, pausedAt: null, endTime: null,
        accumulatedMinutes: 0, exceptionNote: null
      },
      {
        id: 5, moldId: 1, moldCode: 'MD-2026-001', name: '顶针斜顶线切割', moduleType: 'ACCESSORIES',
        operator: '孙七', machineCode: 'WEDM-01', plannedHours: 10, actualHours: 0,
        plannedStart: now + 1 * day, plannedEnd: now + 2 * day,
        status: 'PENDING', startTime: null, pausedAt: null, endTime: null,
        accumulatedMinutes: 0, exceptionNote: null
      },
      {
        id: 6, moldId: 1, moldCode: 'MD-2026-001', name: '总装合模与 T0 试模', moduleType: 'TESTING',
        operator: '周八', machineCode: 'INJ-01', plannedHours: 8, actualHours: 0,
        plannedStart: now + 2 * day, plannedEnd: now + 3 * day,
        status: 'PENDING', startTime: null, pausedAt: null, endTime: null,
        accumulatedMinutes: 0, exceptionNote: null
      },
      {
        id: 7, moldId: 2, moldCode: 'MD-2026-002', name: '模架加工', moduleType: 'FRAME',
        operator: '张三', machineCode: 'CNC-02', plannedHours: 12, actualHours: 11.5,
        plannedStart: now - 16 * day, plannedEnd: now - 13 * day,
        status: 'COMPLETED', startTime: now - 16 * day, pausedAt: null, endTime: now - 13 * day,
        accumulatedMinutes: 690, exceptionNote: null
      },
      {
        id: 8, moldId: 2, moldCode: 'MD-2026-002', name: '型腔镜面放电', moduleType: 'MAIN_PARTS',
        operator: '赵六', machineCode: 'EDM-02', plannedHours: 20, actualHours: 19.0,
        plannedStart: now - 13 * day, plannedEnd: now - 8 * day,
        status: 'COMPLETED', startTime: now - 13 * day, pausedAt: null, endTime: now - 8 * day,
        accumulatedMinutes: 1140, exceptionNote: null
      },
      {
        id: 9, moldId: 2, moldCode: 'MD-2026-002', name: '飞模总装调试', moduleType: 'ASSEMBLY',
        operator: '吴九', machineCode: 'ASSY-01', plannedHours: 10, actualHours: 9.5,
        plannedStart: now - 8 * day, plannedEnd: now - 5 * day,
        status: 'COMPLETED', startTime: now - 8 * day, pausedAt: null, endTime: now - 5 * day,
        accumulatedMinutes: 570, exceptionNote: null
      },
      {
        id: 10, moldId: 2, moldCode: 'MD-2026-002', name: 'T1 试模验收', moduleType: 'TESTING',
        operator: '郑十', machineCode: 'INJ-01', plannedHours: 6, actualHours: 5.5,
        plannedStart: now - 5 * day, plannedEnd: now - 2 * day,
        status: 'COMPLETED', startTime: now - 5 * day, pausedAt: null, endTime: now - 2 * day,
        accumulatedMinutes: 330, exceptionNote: null
      },
      {
        id: 11, moldId: 3, moldCode: 'MD-2026-003', name: '模板平面磨削', moduleType: 'FRAME',
        operator: '张三', machineCode: 'GRIND-01', plannedHours: 8, actualHours: 0,
        plannedStart: now + 1 * day, plannedEnd: now + 2 * day,
        status: 'PENDING', startTime: null, pausedAt: null, endTime: null,
        accumulatedMinutes: 0, exceptionNote: null
      },
      {
        id: 12, moldId: 3, moldCode: 'MD-2026-003', name: '冲头慢走丝线割', moduleType: 'MAIN_PARTS',
        operator: '李四', machineCode: 'WEDM-01', plannedHours: 16, actualHours: 0,
        plannedStart: now + 2 * day, plannedEnd: now + 5 * day,
        status: 'PENDING', startTime: null, pausedAt: null, endTime: null,
        accumulatedMinutes: 0, exceptionNote: null
      },
      {
        id: 13, moldId: 4, moldCode: 'MD-2026-004', name: '压铸模架加工', moduleType: 'FRAME',
        operator: '张三', machineCode: 'CNC-01', plannedHours: 18, actualHours: 19.5,
        plannedStart: now - 14 * day, plannedEnd: now - 10 * day,
        status: 'COMPLETED', startTime: now - 14 * day, pausedAt: null, endTime: now - 10 * day,
        accumulatedMinutes: 1170, exceptionNote: null
      },
      {
        id: 14, moldId: 4, moldCode: 'MD-2026-004', name: 'H13 型芯 CNC 加工', moduleType: 'MAIN_PARTS',
        operator: '王五', machineCode: 'CNC-02', plannedHours: 24, actualHours: 26.0,
        plannedStart: now - 10 * day, plannedEnd: now - 5 * day,
        status: 'COMPLETED', startTime: now - 10 * day, pausedAt: null, endTime: now - 5 * day,
        accumulatedMinutes: 1560, exceptionNote: null
      },
      {
        id: 15, moldId: 4, moldCode: 'MD-2026-004', name: 'T0 飞边与烧焊返修', moduleType: 'REPAIR',
        operator: '郑十', machineCode: 'EDM-02', plannedHours: 10, actualHours: 4.5,
        plannedStart: now - 3 * day, plannedEnd: now - 1 * day,
        status: 'PAUSED', startTime: now - 2 * day, pausedAt: now - 4 * hour, endTime: null,
        accumulatedMinutes: 270, exceptionNote: '缺料等待：氮气弹簧未到库'
      },
      {
        id: 16, moldId: 5, moldCode: 'MD-2026-005', name: '全套加工及终检交付', moduleType: 'TESTING',
        operator: '吴九', machineCode: 'INJ-01', plannedHours: 12, actualHours: 11.0,
        plannedStart: now - 12 * day, plannedEnd: now - 4 * day,
        status: 'COMPLETED', startTime: now - 12 * day, pausedAt: null, endTime: now - 4 * day,
        accumulatedMinutes: 660, exceptionNote: null
      }
    ],
    blueprints: [
      { id: 1, moldId: 1, name: '模具总装图', version: 'V1.2', url: 'https://example.com/blueprints/md-2026-001-assembly.pdf', createdAt: now - 9 * day },
      { id: 2, moldId: 1, name: '模架结构图', version: 'V1.0', url: 'https://example.com/blueprints/md-2026-001-frame.pdf', createdAt: now - 9 * day },
      { id: 3, moldId: 1, name: '三大件型腔图', version: 'V1.1', url: 'https://example.com/blueprints/md-2026-001-cavity.pdf', createdAt: now - 8 * day },
      { id: 4, moldId: 2, name: '模具总装图', version: 'V2.0', url: 'https://example.com/blueprints/md-2026-002-assembly.pdf', createdAt: now - 16 * day },
      { id: 5, moldId: 3, name: '级进冲压排样图', version: 'V1.0', url: 'https://example.com/blueprints/md-2026-003-strip.pdf', createdAt: now - 2 * day },
      { id: 6, moldId: 4, name: '型芯修模图', version: 'V1.3', url: 'https://example.com/blueprints/md-2026-004-repair.pdf', createdAt: now - 2 * day },
      { id: 7, moldId: 5, name: '验收归档图', version: 'V1.0', url: 'https://example.com/blueprints/md-2026-005-final.pdf', createdAt: now - 4 * day }
    ],
    materials: [
      { id: 1, code: 'MAT-001', name: 'P20模具钢', specification: '200×300×50mm', unit: '块', unitPrice: 1450, currentStock: 24, safetyStock: 10 },
      { id: 2, code: 'MAT-002', name: '718H模具钢', specification: '250×400×60mm', unit: '块', unitPrice: 2300, currentStock: 7, safetyStock: 10 },
      { id: 3, code: 'MAT-003', name: 'S136H镜面钢', specification: '300×500×80mm', unit: '块', unitPrice: 3600, currentStock: 18, safetyStock: 8 },
      { id: 4, code: 'MAT-004', name: '精密导柱', specification: 'Φ30×200mm', unit: '根', unitPrice: 85, currentStock: 56, safetyStock: 20 },
      { id: 5, code: 'MAT-005', name: '自润滑导套', specification: 'Φ30×50mm', unit: '个', unitPrice: 62, currentStock: 110, safetyStock: 30 },
      { id: 6, code: 'MAT-006', name: '氮气弹簧', specification: 'Φ50×80mm', unit: '个', unitPrice: 320, currentStock: 8, safetyStock: 20 },
      { id: 7, code: 'MAT-007', name: 'SKD61顶针', specification: 'Φ10×200mm', unit: '根', unitPrice: 28, currentStock: 42, safetyStock: 30 },
      { id: 8, code: 'MAT-008', name: '高温模具润滑脂', specification: '5kg/桶', unit: '桶', unitPrice: 410, currentStock: 6, safetyStock: 5 }
    ],
    transactions: [
      { id: 1, materialId: 1, materialCode: 'MAT-001', materialName: 'P20模具钢', moldId: null, moldCode: null, type: 'IN', quantity: 10, unitPrice: 1450, totalCost: 14500, beforeStock: 14, afterStock: 24, remark: '月度采购补库', createdAt: now - 5 * day },
      { id: 2, materialId: 2, materialCode: 'MAT-002', materialName: '718H模具钢', moldId: 1, moldCode: 'MD-2026-001', type: 'OUT', quantity: 4, unitPrice: 2300, totalCost: 9200, beforeStock: 11, afterStock: 7, remark: '型腔开料领用', createdAt: now - 4 * day },
      { id: 3, materialId: 4, materialCode: 'MAT-004', materialName: '精密导柱', moldId: 1, moldCode: 'MD-2026-001', type: 'OUT', quantity: 8, unitPrice: 85, totalCost: 680, beforeStock: 64, afterStock: 56, remark: '模架标准件配齐', createdAt: now - 3 * day },
      { id: 4, materialId: 6, materialCode: 'MAT-006', materialName: '氮气弹簧', moldId: 4, moldCode: 'MD-2026-004', type: 'OUT', quantity: 12, unitPrice: 320, totalCost: 3840, beforeStock: 20, afterStock: 8, remark: '压铸滑块氮气缸领料', createdAt: now - 2 * day },
      { id: 5, materialId: 3, materialCode: 'MAT-003', materialName: 'S136H镜面钢', moldId: 4, moldCode: 'MD-2026-004', type: 'OUT', quantity: 2, unitPrice: 3600, totalCost: 7200, beforeStock: 20, afterStock: 18, remark: '补焊镶件备料', createdAt: now - 1 * day },
      { id: 6, materialId: 7, materialCode: 'MAT-007', materialName: 'SKD61顶针', moldId: 1, moldCode: 'MD-2026-001', type: 'OUT', quantity: 16, unitPrice: 28, totalCost: 448, beforeStock: 58, afterStock: 42, remark: '顶出系统配齐', createdAt: now - 8 * hour }
    ],
    trials: [
      {
        id: 1,
        moldId: 4,
        trialRound: 'T0',
        trialDate: now - 3 * day,
        machineCode: 'INJ-01',
        result: 'FAIL',
        defectSummary: '分型面局部跑披锋（飞边 0.18mm），右侧滑块抽芯轻微卡滞',
        rootCause: '滑块锁紧楔角预压量不足，分型面局部未完全研配贴合',
        correctiveAction: '补焊楔紧面并加磨 0.08mm 预压，重研分型面红丹贴合度 ≥85%',
        owner: '郑十',
        issueStatus: 'IN_REPAIR',
        photoUrl: ''
      },
      {
        id: 2,
        moldId: 1,
        trialRound: 'T0',
        trialDate: now - 1 * day,
        machineCode: 'INJ-01',
        result: 'CONDITIONAL',
        defectSummary: '加强筋根部有轻微困气缩痕，尺寸 98% 合格',
        rootCause: '末端筋位排气槽深度不足',
        correctiveAction: '在筋位末端加开 0.02mm 排气槽并电火花清理',
        owner: '赵六',
        issueStatus: 'OPEN',
        photoUrl: ''
      },
      {
        id: 3,
        moldId: 2,
        trialRound: 'T0',
        trialDate: now - 6 * day,
        machineCode: 'INJ-01',
        result: 'FAIL',
        defectSummary: '风道口浇口处有明显流纹与拉白',
        rootCause: '点浇口尺寸偏小，保压切换过早',
        correctiveAction: '点浇口扩大至 Φ1.6mm，并抛光流道表面至 Ra0.2',
        owner: '吴九',
        issueStatus: 'CLOSED',
        photoUrl: ''
      },
      {
        id: 4,
        moldId: 2,
        trialRound: 'T1',
        trialDate: now - 2 * day,
        machineCode: 'INJ-01',
        result: 'PASS',
        defectSummary: '外观无流纹飞边，关键尺寸 CPK > 1.33，客户签样通过',
        rootCause: '',
        correctiveAction: '可转入量产交付',
        owner: '郑十',
        issueStatus: 'CLOSED',
        photoUrl: ''
      }
    ]
  }
}

function loadState() {
  try {
    const raw = localStorage.getItem(STORAGE_KEY)
    if (raw) return JSON.parse(raw)
  } catch (e) {
    console.warn('Failed to parse mock state, resetting:', e)
  }
  const seed = createSeedState()
  saveState(seed)
  return seed
}

function saveState(state) {
  try {
    localStorage.setItem(STORAGE_KEY, JSON.stringify(state))
  } catch (e) {
    console.warn('Failed to persist mock state:', e)
  }
}

function clone(val) {
  return JSON.parse(JSON.stringify(val))
}

function recalculateMold(state, moldId) {
  const mold = state.molds.find(m => m.id === Number(moldId))
  if (!mold) return
  const list = state.processes.filter(p => p.moldId === Number(moldId))
  const total = list.length
  const completed = list.filter(p => normalizeProcessStatus(p.status) === 'COMPLETED').length
  const active = list.filter(p => {
    const st = normalizeProcessStatus(p.status)
    return st === 'PROCESSING' || st === 'PAUSED'
  }).length

  mold.progress = total === 0 ? 0 : Math.round((completed * 100) / total)
  if (total > 0 && completed === total) {
    mold.status = 'COMPLETED'
    if (!mold.startProductionTime) mold.startProductionTime = Date.now()
    if (!mold.completionTime) mold.completionTime = Date.now()
  } else if (completed > 0 || active > 0) {
    mold.status = 'PROCESSING'
    if (!mold.startProductionTime) mold.startProductionTime = Date.now()
    mold.completionTime = null
  } else {
    mold.status = 'PENDING'
    mold.completionTime = null
  }
}

export function resetMockData() {
  const seed = createSeedState()
  saveState(seed)
  return seed
}

export const moldMock = {
  getList() {
    const state = loadState()
    return clone([...state.molds].sort((a, b) => (b.orderTime || 0) - (a.orderTime || 0)))
  },
  getById(id) {
    const state = loadState()
    const mold = state.molds.find(m => m.id === Number(id))
    if (!mold) throw new Error(`模具不存在，id: ${id}`)
    return clone(mold)
  },
  getStatistics() {
    const state = loadState()
    return {
      totalMolds: state.molds.length,
      processingMolds: state.molds.filter(m => normalizeMoldStatus(m.status) === 'PROCESSING').length,
      completedMolds: state.molds.filter(m => normalizeMoldStatus(m.status) === 'COMPLETED').length,
      pendingMolds: state.molds.filter(m => normalizeMoldStatus(m.status) === 'PENDING').length
    }
  },
  create(data) {
    const state = loadState()
    if (state.molds.some(m => m.moldCode === data.moldCode)) {
      throw new Error(`模具编号已存在: ${data.moldCode}`)
    }
    const item = {
      id: state.nextId.mold++,
      moldCode: data.moldCode,
      customerName: data.customerName || '',
      productName: data.productName || '',
      moldType: data.moldType || '注塑模',
      cavityCount: data.cavityCount || '1出1',
      manager: data.manager || '',
      dueDate: data.dueDate ? new Date(data.dueDate).getTime() : null,
      budgetCost: data.budgetCost !== undefined ? Number(data.budgetCost) : null,
      priority: Number(data.priority) || 2,
      status: normalizeMoldStatus(data.status || 'PENDING'),
      progress: Number(data.progress) || 0,
      orderTime: data.orderTime ? new Date(data.orderTime).getTime() : Date.now(),
      startProductionTime: null,
      completionTime: null
    }
    state.molds.unshift(item)
    saveState(state)
    return clone(item)
  },
  update(id, data) {
    const state = loadState()
    const mold = state.molds.find(m => m.id === Number(id))
    if (!mold) throw new Error(`模具不存在，id: ${id}`)
    if (data.moldCode && data.moldCode !== mold.moldCode) {
      if (state.molds.some(m => m.moldCode === data.moldCode && m.id !== mold.id)) {
        throw new Error(`模具编号已存在: ${data.moldCode}`)
      }
      mold.moldCode = data.moldCode
    }
    if (data.customerName !== undefined) mold.customerName = data.customerName
    if (data.productName !== undefined) mold.productName = data.productName
    if (data.moldType !== undefined) mold.moldType = data.moldType
    if (data.cavityCount !== undefined) mold.cavityCount = data.cavityCount
    if (data.manager !== undefined) mold.manager = data.manager
    if (data.dueDate !== undefined) mold.dueDate = data.dueDate ? new Date(data.dueDate).getTime() : null
    if (data.budgetCost !== undefined) mold.budgetCost = data.budgetCost !== null ? Number(data.budgetCost) : null
    if (data.priority !== undefined) mold.priority = Number(data.priority)
    if (data.status) mold.status = normalizeMoldStatus(data.status)
    if (data.progress !== undefined) mold.progress = Number(data.progress)
    if (data.orderTime) mold.orderTime = new Date(data.orderTime).getTime()
    saveState(state)
    return clone(mold)
  },
  delete(id) {
    const state = loadState()
    const numId = Number(id)
    state.molds = state.molds.filter(m => m.id !== numId)
    state.processes = state.processes.filter(p => p.moldId !== numId)
    state.blueprints = state.blueprints.filter(b => b.moldId !== numId)
    state.trials = (state.trials || []).filter(t => t.moldId !== numId)
    saveState(state)
  },
  start(id) {
    const state = loadState()
    const mold = state.molds.find(m => m.id === Number(id))
    if (!mold) throw new Error(`模具不存在，id: ${id}`)
    if (mold.status === 'PROCESSING') throw new Error('模具已在生产中')
    if (mold.status === 'COMPLETED') throw new Error('模具已完成，无法开始生产')
    mold.status = 'PROCESSING'
    if (!mold.startProductionTime) mold.startProductionTime = Date.now()
    saveState(state)
    return clone(mold)
  },
  complete(id) {
    const state = loadState()
    const mold = state.molds.find(m => m.id === Number(id))
    if (!mold) throw new Error(`模具不存在，id: ${id}`)
    if (mold.status === 'COMPLETED') throw new Error('模具已完成')
    if (mold.status === 'PENDING') throw new Error('模具未开始生产')
    mold.status = 'COMPLETED'
    mold.progress = 100
    mold.completionTime = Date.now()
    saveState(state)
    return clone(mold)
  },
  updateProgress(id, progress) {
    const state = loadState()
    const mold = state.molds.find(m => m.id === Number(id))
    if (!mold) throw new Error(`模具不存在，id: ${id}`)
    mold.progress = Number(progress)
    if (mold.progress === 100) {
      mold.status = 'COMPLETED'
      mold.completionTime = Date.now()
    } else if (mold.progress > 0 && mold.status === 'PENDING') {
      mold.status = 'PROCESSING'
      mold.startProductionTime = mold.startProductionTime || Date.now()
    }
    saveState(state)
    return clone(mold)
  }
}

function validateSchedule(processes, item, previous) {
  item.machineCode = (item.machineCode || '').trim().toUpperCase()
  const completed = item.status === 'COMPLETED'
  if (previous && item.machineCode === (previous.machineCode || '').trim().toUpperCase()
    && item.plannedStart === previous.plannedStart && item.plannedEnd === previous.plannedEnd
    && item.plannedHours === previous.plannedHours && completed === (previous.status === 'COMPLETED')) {
    return
  }
  if (item.plannedHours != null && (!Number.isFinite(item.plannedHours) || item.plannedHours <= 0)) {
    throw new Error('计划工时必须大于 0')
  }
  if (item.plannedStart == null) {
    if (item.plannedEnd != null) throw new Error('请填写计划开始时间')
    return
  }
  const end = plannedFinish(item)
  if (!(end > item.plannedStart)) throw new Error('计划完成时间必须晚于计划开始时间')
  if (!item.machineCode || completed) return

  const other = processes.find(p => p.id !== item.id && normalizeProcessStatus(p.status) !== 'COMPLETED'
    && p.machineCode?.trim().toUpperCase() === item.machineCode && p.plannedStart != null
    && p.plannedStart < end && plannedFinish(p) > item.plannedStart)
  if (other) {
    const format = time => dayjs(time).format('YYYY-MM-DD HH:mm:ss')
    throw new Error(`机台 ${item.machineCode} 排程冲突：${other.moldCode}「${other.name}」已占用 ${format(other.plannedStart)} 至 ${format(plannedFinish(other))}`)
  }
}

export const processMock = {
  applySchedule(changes, startAt, moldId) {
    const state = loadState()
    const { rows } = planSchedule(state.processes, state.molds, startAt, moldId)
    if (dayjs(startAt).isBefore(dayjs()) ||
        JSON.stringify(rows.map(row => row.change)) !== JSON.stringify(changes)) {
      throw new Error('排程数据已变化或起点已过，请刷新预览')
    }
    for (const { task, change } of rows) {
      task.plannedStart = dayjs(change.start).valueOf()
      task.plannedEnd = dayjs(change.end).valueOf()
    }
    for (const { task } of rows) validateSchedule(state.processes, task)
    localStorage.setItem(STORAGE_KEY, JSON.stringify(state))
  },
  getSchedule() {
    const state = loadState()
    return clone(state.processes)
  },
  getByMoldId(moldId) {
    const state = loadState()
    return clone(state.processes.filter(p => p.moldId === Number(moldId)))
  },
  getByMoldIdAndModule(moldId, moduleType) {
    const state = loadState()
    const target = normalizeModuleType(moduleType)
    return clone(
      state.processes.filter(p => p.moldId === Number(moldId) && normalizeModuleType(p.moduleType) === target)
    )
  },
  getById(id) {
    const state = loadState()
    const item = state.processes.find(p => p.id === Number(id))
    if (!item) throw new Error(`工序不存在，id: ${id}`)
    return clone(item)
  },
  create(data) {
    const state = loadState()
    const mold = state.molds.find(m => m.id === Number(data.moldId))
    const item = {
      id: state.nextId.process++,
      moldId: Number(data.moldId),
      moldCode: mold?.moldCode || '',
      name: data.name,
      moduleType: normalizeModuleType(data.moduleType),
      operator: data.operator || '',
      machineCode: data.machineCode || '',
      plannedHours: data.plannedHours !== undefined && data.plannedHours !== null ? Number(data.plannedHours) : null,
      actualHours: 0,
      plannedStart: data.plannedStart ? new Date(data.plannedStart).getTime() : null,
      plannedEnd: data.plannedEnd ? new Date(data.plannedEnd).getTime() : null,
      status: normalizeProcessStatus(data.status || 'PENDING'),
      startTime: null,
      pausedAt: null,
      endTime: null,
      accumulatedMinutes: 0,
      exceptionNote: data.exceptionNote || null
    }
    if (item.status === 'PROCESSING') item.startTime = Date.now()
    if (item.status === 'COMPLETED') {
      item.startTime = Date.now()
      item.endTime = Date.now()
    }
    validateSchedule(state.processes, item)
    state.processes.push(item)
    recalculateMold(state, item.moldId)
    saveState(state)
    return clone(item)
  },
  update(id, data) {
    const state = loadState()
    const item = state.processes.find(p => p.id === Number(id))
    if (!item) throw new Error(`工序不存在，id: ${id}`)
    const previous = { ...item }
    item.name = data.name
    item.moduleType = normalizeModuleType(data.moduleType)
    item.operator = data.operator || ''
    if (data.machineCode !== undefined) item.machineCode = data.machineCode
    if (data.plannedHours != null) item.plannedHours = Number(data.plannedHours)
    if (data.plannedStart !== undefined) item.plannedStart = data.plannedStart ? new Date(data.plannedStart).getTime() : null
    if (data.plannedEnd !== undefined) item.plannedEnd = data.plannedEnd ? new Date(data.plannedEnd).getTime() : null
    if (data.exceptionNote !== undefined) item.exceptionNote = data.exceptionNote
    if (data.status && normalizeProcessStatus(data.status) !== item.status) {
      item.status = normalizeProcessStatus(data.status)
      if (item.status === 'PENDING') {
        item.startTime = null
        item.pausedAt = null
        item.endTime = null
        item.accumulatedMinutes = 0
        item.actualHours = 0
      } else if (item.status === 'PROCESSING') {
        item.startTime = item.startTime || Date.now()
        item.pausedAt = null
        item.endTime = null
      } else if (item.status === 'PAUSED') {
        item.pausedAt = Date.now()
      } else if (item.status === 'COMPLETED') {
        item.startTime = item.startTime || Date.now()
        item.pausedAt = null
        item.endTime = Date.now()
      }
    }
    validateSchedule(state.processes, item, previous)
    recalculateMold(state, item.moldId)
    saveState(state)
    return clone(item)
  },
  delete(id) {
    const state = loadState()
    const item = state.processes.find(p => p.id === Number(id))
    if (!item) throw new Error(`工序不存在，id: ${id}`)
    const moldId = item.moldId
    state.processes = state.processes.filter(p => p.id !== Number(id))
    recalculateMold(state, moldId)
    saveState(state)
  },
  start(id) {
    const state = loadState()
    const item = state.processes.find(p => p.id === Number(id))
    if (!item) throw new Error(`工序不存在，id: ${id}`)
    if (item.status === 'PROCESSING') throw new Error('工序已在进行中')
    if (item.status === 'COMPLETED') throw new Error('工序已完成')
    item.status = 'PROCESSING'
    item.startTime = Date.now()
    item.pausedAt = null
    item.exceptionNote = null
    recalculateMold(state, item.moldId)
    saveState(state)
    return clone(item)
  },
  pause(id, reason) {
    const state = loadState()
    const item = state.processes.find(p => p.id === Number(id))
    if (!item) throw new Error(`工序不存在，id: ${id}`)
    if (item.status !== 'PROCESSING') throw new Error('仅进行中的工序可暂停')
    const currentTime = Date.now()
    const diffMin = item.startTime ? Math.max(0, Math.floor((currentTime - item.startTime) / 60000)) : 0
    item.accumulatedMinutes = (item.accumulatedMinutes || 0) + diffMin
    item.actualHours = Math.round((item.accumulatedMinutes / 60) * 100) / 100
    item.pausedAt = currentTime
    item.exceptionNote = reason?.trim() || '暂停待料/异常'
    item.status = 'PAUSED'
    recalculateMold(state, item.moldId)
    saveState(state)
    return clone(item)
  },
  resume(id) {
    const state = loadState()
    const item = state.processes.find(p => p.id === Number(id))
    if (!item) throw new Error(`工序不存在，id: ${id}`)
    if (item.status !== 'PAUSED') throw new Error('仅暂停中的工序可恢复')
    item.status = 'PROCESSING'
    item.startTime = Date.now()
    item.pausedAt = null
    recalculateMold(state, item.moldId)
    saveState(state)
    return clone(item)
  },
  complete(id) {
    const state = loadState()
    const item = state.processes.find(p => p.id === Number(id))
    if (!item) throw new Error(`工序不存在，id: ${id}`)
    if (item.status === 'COMPLETED') throw new Error('工序已完成')
    if (item.status === 'PENDING') throw new Error('工序未开始')
    const currentTime = Date.now()
    if (item.status === 'PROCESSING' && item.startTime) {
      const diffMin = Math.max(0, Math.floor((currentTime - item.startTime) / 60000))
      item.accumulatedMinutes = (item.accumulatedMinutes || 0) + diffMin
    }
    item.actualHours = Math.round((item.accumulatedMinutes / 60) * 100) / 100
    item.status = 'COMPLETED'
    item.pausedAt = null
    item.endTime = currentTime
    recalculateMold(state, item.moldId)
    saveState(state)
    return clone(item)
  }
}

export const blueprintMock = {
  getByMoldId(moldId) {
    const state = loadState()
    return clone(
      state.blueprints
        .filter(b => b.moldId === Number(moldId))
        .sort((a, b) => (b.createdAt || 0) - (a.createdAt || 0))
    )
  },
  getById(id) {
    const state = loadState()
    const item = state.blueprints.find(b => b.id === Number(id))
    if (!item) throw new Error(`图纸不存在，id: ${id}`)
    return clone(item)
  },
  create(data) {
    const state = loadState()
    const item = {
      id: state.nextId.blueprint++,
      moldId: Number(data.moldId),
      name: data.name,
      version: data.version,
      url: data.url || '',
      createdAt: Date.now()
    }
    state.blueprints.unshift(item)
    saveState(state)
    return clone(item)
  },
  update(id, data) {
    const state = loadState()
    const item = state.blueprints.find(b => b.id === Number(id))
    if (!item) throw new Error(`图纸不存在，id: ${id}`)
    item.name = data.name
    item.version = data.version
    item.url = data.url || ''
    saveState(state)
    return clone(item)
  },
  delete(id) {
    const state = loadState()
    state.blueprints = state.blueprints.filter(b => b.id !== Number(id))
    saveState(state)
  }
}

export const materialMock = {
  getList() {
    const state = loadState()
    return clone(state.materials)
  },
  getById(id) {
    const state = loadState()
    const item = state.materials.find(m => m.id === Number(id))
    if (!item) throw new Error(`物料不存在，id: ${id}`)
    return clone(item)
  },
  getStatistics() {
    const state = loadState()
    const totalMaterials = state.materials.length
    const lowStockCount = state.materials.filter(m => m.currentStock < m.safetyStock).length
    return {
      totalMaterials,
      lowStockCount,
      normalStockCount: totalMaterials - lowStockCount
    }
  },
  search(keyword) {
    const state = loadState()
    const kw = (keyword || '').trim().toLowerCase()
    if (!kw) return clone(state.materials)
    return clone(
      state.materials.filter(
        m => m.code.toLowerCase().includes(kw) || m.name.toLowerCase().includes(kw)
      )
    )
  },
  create(data) {
    const state = loadState()
    if (state.materials.some(m => m.code === data.code)) {
      throw new Error(`物料编号已存在: ${data.code}`)
    }
    const item = {
      id: state.nextId.material++,
      code: data.code,
      name: data.name,
      specification: data.specification || '',
      unit: data.unit || '个',
      unitPrice: Number(data.unitPrice) || 0,
      currentStock: Number(data.currentStock) || 0,
      safetyStock: Number(data.safetyStock) || 0
    }
    state.materials.unshift(item)
    saveState(state)
    return clone(item)
  },
  update(id, data) {
    const state = loadState()
    const item = state.materials.find(m => m.id === Number(id))
    if (!item) throw new Error(`物料不存在，id: ${id}`)
    if (data.code && data.code !== item.code) {
      if (state.materials.some(m => m.code === data.code && m.id !== item.id)) {
        throw new Error(`物料编号已存在: ${data.code}`)
      }
      item.code = data.code
    }
    item.name = data.name
    item.specification = data.specification || ''
    item.unit = data.unit || '个'
    if (data.unitPrice !== undefined) item.unitPrice = Number(data.unitPrice) || 0
    item.safetyStock = Number(data.safetyStock) || 0
    saveState(state)
    return clone(item)
  },
  delete(id) {
    const state = loadState()
    state.materials = state.materials.filter(m => m.id !== Number(id))
    saveState(state)
  },
  inStock(id, data) {
    const state = loadState()
    const item = state.materials.find(m => m.id === Number(id))
    if (!item) throw new Error(`物料不存在，id: ${id}`)
    const qty = Number(data.quantity)
    if (!qty || qty <= 0) throw new Error('入库数量必须大于0')
    const before = item.currentStock
    const after = before + qty
    const unitPrice = Number(item.unitPrice) || 0
    item.currentStock = after
    state.transactions.unshift({
      id: state.nextId.transaction++,
      materialId: item.id,
      materialCode: item.code,
      materialName: item.name,
      moldId: null,
      moldCode: null,
      type: 'IN',
      quantity: qty,
      unitPrice,
      totalCost: unitPrice * qty,
      beforeStock: before,
      afterStock: after,
      remark: data.remark || '',
      createdAt: Date.now()
    })
    saveState(state)
    return clone(item)
  },
  outStock(id, data) {
    const state = loadState()
    const item = state.materials.find(m => m.id === Number(id))
    if (!item) throw new Error(`物料不存在，id: ${id}`)
    const qty = Number(data.quantity)
    if (!qty || qty <= 0) throw new Error('出库数量必须大于0')
    const before = item.currentStock
    if (before < qty) throw new Error(`库存不足，当前库存: ${before}`)
    const mold = data.moldId ? state.molds.find(m => m.id === Number(data.moldId)) : null
    const after = before - qty
    const unitPrice = Number(item.unitPrice) || 0
    item.currentStock = after
    state.transactions.unshift({
      id: state.nextId.transaction++,
      materialId: item.id,
      materialCode: item.code,
      materialName: item.name,
      moldId: mold ? mold.id : null,
      moldCode: mold ? mold.moldCode : null,
      type: 'OUT',
      quantity: qty,
      unitPrice,
      totalCost: unitPrice * qty,
      beforeStock: before,
      afterStock: after,
      remark: data.remark || '',
      createdAt: Date.now()
    })
    saveState(state)
    return clone(item)
  },
  getTransactions(materialId) {
    const state = loadState()
    return clone(state.transactions.filter(t => t.materialId === Number(materialId)))
  },
  getRecentTransactions() {
    const state = loadState()
    return clone(state.transactions.slice(0, 50))
  },
  getMoldCost(moldId) {
    const state = loadState()
    const mold = state.molds.find(m => m.id === Number(moldId))
    if (!mold) throw new Error(`模具不存在，id: ${moldId}`)
    const list = state.transactions.filter(t => t.moldId === Number(moldId))
    const totalCost = list
      .filter(t => t.type === 'OUT')
      .reduce((sum, t) => sum + (Number(t.totalCost) || 0), 0)
    return clone({
      moldId: mold.id,
      moldCode: mold.moldCode,
      totalCost,
      transactions: list
    })
  }
}

export const trialMock = {
  getByMoldId(moldId) {
    const state = loadState()
    return clone(
      (state.trials || [])
        .filter(t => t.moldId === Number(moldId))
        .sort((a, b) => (b.trialDate || 0) - (a.trialDate || 0))
    )
  },
  create(data) {
    const state = loadState()
    if (!state.trials) state.trials = []
    if (!state.nextId.trial) state.nextId.trial = 1
    const item = {
      id: state.nextId.trial++,
      moldId: Number(data.moldId),
      trialRound: data.trialRound,
      trialDate: data.trialDate ? new Date(data.trialDate).getTime() : Date.now(),
      machineCode: data.machineCode || 'INJ-01',
      result: data.result || 'FAIL',
      defectSummary: data.defectSummary || '',
      rootCause: data.rootCause || '',
      correctiveAction: data.correctiveAction || '',
      owner: data.owner || '',
      issueStatus: data.issueStatus || (data.result === 'PASS' ? 'CLOSED' : 'OPEN'),
      photoUrl: data.photoUrl || ''
    }
    state.trials.unshift(item)
    saveState(state)
    return clone(item)
  },
  update(id, data) {
    const state = loadState()
    const item = (state.trials || []).find(t => t.id === Number(id))
    if (!item) throw new Error(`试模记录不存在，id: ${id}`)
    Object.assign(item, {
      trialRound: data.trialRound ?? item.trialRound,
      trialDate: data.trialDate ? new Date(data.trialDate).getTime() : item.trialDate,
      machineCode: data.machineCode ?? item.machineCode,
      result: data.result ?? item.result,
      defectSummary: data.defectSummary ?? item.defectSummary,
      rootCause: data.rootCause ?? item.rootCause,
      correctiveAction: data.correctiveAction ?? item.correctiveAction,
      owner: data.owner ?? item.owner,
      issueStatus: data.issueStatus ?? item.issueStatus,
      photoUrl: data.photoUrl ?? item.photoUrl
    })
    saveState(state)
    return clone(item)
  },
  updateStatus(id, issueStatus) {
    const state = loadState()
    const item = (state.trials || []).find(t => t.id === Number(id))
    if (!item) throw new Error(`试模记录不存在，id: ${id}`)
    item.issueStatus = issueStatus
    saveState(state)
    return clone(item)
  },
  delete(id) {
    const state = loadState()
    state.trials = (state.trials || []).filter(t => t.id !== Number(id))
    saveState(state)
  }
}

export const authMock = {
  login({ username, password }) {
    const state = loadState()
    const users = state.users || createSeedState().users
    const found = users.find(u => u.username === username && u.password === password)
    if (!found) throw new Error('用户名或密码错误')
    const safeUser = { id: found.id, username: found.username, fullName: found.fullName, role: found.role }
    return {
      token: `mock-jwt-${found.id}-${found.username}`,
      user: safeUser
    }
  },
  register({ username, password, fullName }) {
    const state = loadState()
    if (!state.users) state.users = createSeedState().users
    if (!state.nextId.user) state.nextId.user = 3
    if (state.users.some(u => u.username === username)) {
      throw new Error(`用户名已存在: ${username}`)
    }
    if (!password || password.length < 6) {
      throw new Error('密码长度至少6位')
    }
    const newUser = {
      id: state.nextId.user++,
      username: username.trim(),
      password,
      fullName: fullName?.trim() || username.trim(),
      role: 'OPERATOR'
    }
    state.users.push(newUser)
    saveState(state)
    const safeUser = { id: newUser.id, username: newUser.username, fullName: newUser.fullName, role: newUser.role }
    return {
      token: `mock-jwt-${newUser.id}-${newUser.username}`,
      user: safeUser
    }
  },
  me(token) {
    if (!token) throw new Error('未登录或登录已过期')
    const state = loadState()
    const users = state.users || createSeedState().users
    const found = users.find(u => token === `mock-jwt-${u.id}-${u.username}`)
    if (!found) throw new Error('未登录或登录已过期')
    return { id: found.id, username: found.username, fullName: found.fullName, role: found.role }
  }
}
