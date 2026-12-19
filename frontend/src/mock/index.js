import { normalizeModuleType, normalizeMoldStatus, normalizeProcessStatus } from '../utils/format'

const STORAGE_KEY = 'mold_lean_mock_v2'

const now = Date.now()
const hour = 3600 * 1000
const day = 24 * hour

function createSeedState() {
  return {
    nextId: {
      mold: 6,
      process: 17,
      blueprint: 9,
      material: 9,
      transaction: 7,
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
        priority: 1,
        status: 'PROCESSING',
        progress: 50,
        orderTime: now - 6 * day,
        startProductionTime: now - 5 * day,
        completionTime: null
      },
      {
        id: 2,
        moldCode: 'MD-2026-002',
        priority: 2,
        status: 'COMPLETED',
        progress: 100,
        orderTime: now - 12 * day,
        startProductionTime: now - 11 * day,
        completionTime: now - 2 * day
      },
      {
        id: 3,
        moldCode: 'MD-2026-003',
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
        priority: 2,
        status: 'PROCESSING',
        progress: 67,
        orderTime: now - 8 * day,
        startProductionTime: now - 7 * day,
        completionTime: null
      },
      {
        id: 5,
        moldCode: 'MD-2026-005',
        priority: 4,
        status: 'COMPLETED',
        progress: 100,
        orderTime: now - 15 * day,
        startProductionTime: now - 14 * day,
        completionTime: now - 4 * day
      }
    ],
    processes: [
      // Mold 1 (6 processes -> 3 completed = 50%)
      { id: 1, moldId: 1, name: '模架下料', moduleType: 'FRAME', operator: '张三', status: 'COMPLETED', startTime: now - 5 * day, endTime: now - 4 * day },
      { id: 2, moldId: 1, name: '模架粗/精加工', moduleType: 'FRAME', operator: '李四', status: 'COMPLETED', startTime: now - 4 * day, endTime: now - 3 * day },
      { id: 3, moldId: 1, name: '三大件热处理', moduleType: 'MAIN_PARTS', operator: '王五', status: 'COMPLETED', startTime: now - 3 * day, endTime: now - 2 * day },
      { id: 4, moldId: 1, name: '电火花/线切割', moduleType: 'MAIN_PARTS', operator: '赵六', status: 'PROCESSING', startTime: now - 2 * day, endTime: null },
      { id: 5, moldId: 1, name: '标准辅料齐套', moduleType: 'ACCESSORIES', operator: '孙七', status: 'PENDING', startTime: null, endTime: null },
      { id: 6, moldId: 1, name: '总装与试模', moduleType: 'ASSEMBLY', operator: '周八', status: 'PENDING', startTime: null, endTime: null },

      // Mold 2 (completed)
      { id: 7, moldId: 2, name: '模架加工', moduleType: 'FRAME', operator: '张三', status: 'COMPLETED', startTime: now - 11 * day, endTime: now - 9 * day },
      { id: 8, moldId: 2, name: '三大件精磨', moduleType: 'MAIN_PARTS', operator: '赵六', status: 'COMPLETED', startTime: now - 9 * day, endTime: now - 6 * day },
      { id: 9, moldId: 2, name: '总装调试', moduleType: 'ASSEMBLY', operator: '吴九', status: 'COMPLETED', startTime: now - 6 * day, endTime: now - 4 * day },
      { id: 10, moldId: 2, name: '首次试模验收', moduleType: 'TESTING', operator: '郑十', status: 'COMPLETED', startTime: now - 4 * day, endTime: now - 2 * day },

      // Mold 3 (pending)
      { id: 11, moldId: 3, name: '模架开料', moduleType: 'FRAME', operator: '张三', status: 'PENDING', startTime: null, endTime: null },
      { id: 12, moldId: 3, name: '三大件粗加工', moduleType: 'MAIN_PARTS', operator: '李四', status: 'PENDING', startTime: null, endTime: null },

      // Mold 4 (3 processes -> 2 completed = 67%)
      { id: 13, moldId: 4, name: '模架加工', moduleType: 'FRAME', operator: '张三', status: 'COMPLETED', startTime: now - 7 * day, endTime: now - 5 * day },
      { id: 14, moldId: 4, name: '三大件 CNC', moduleType: 'MAIN_PARTS', operator: '王五', status: 'COMPLETED', startTime: now - 5 * day, endTime: now - 3 * day },
      { id: 15, moldId: 4, name: '试模异常返修', moduleType: 'REPAIR', operator: '郑十', status: 'PROCESSING', startTime: now - 12 * hour, endTime: null },

      // Mold 5 (completed)
      { id: 16, moldId: 5, name: '全套加工及试模', moduleType: 'TESTING', operator: '吴九', status: 'COMPLETED', startTime: now - 14 * day, endTime: now - 4 * day }
    ],
    blueprints: [
      { id: 1, moldId: 1, name: '模具总装图', version: 'V1.2', url: 'https://example.com/blueprints/md-2026-001-assembly.pdf', createdAt: now - 6 * day },
      { id: 2, moldId: 1, name: '模架结构图', version: 'V1.0', url: 'https://example.com/blueprints/md-2026-001-frame.pdf', createdAt: now - 6 * day },
      { id: 3, moldId: 1, name: '三大件型腔图', version: 'V1.1', url: 'https://example.com/blueprints/md-2026-001-cavity.pdf', createdAt: now - 5 * day },
      { id: 4, moldId: 2, name: '模具总装图', version: 'V2.0', url: 'https://example.com/blueprints/md-2026-002-assembly.pdf', createdAt: now - 12 * day },
      { id: 5, moldId: 3, name: '模具总装图', version: 'V1.0', url: 'https://example.com/blueprints/md-2026-003-assembly.pdf', createdAt: now - 2 * day },
      { id: 6, moldId: 4, name: '型芯修模图', version: 'V1.3', url: 'https://example.com/blueprints/md-2026-004-repair.pdf', createdAt: now - 1 * day },
      { id: 7, moldId: 5, name: '验收归档图', version: 'V1.0', url: 'https://example.com/blueprints/md-2026-005-final.pdf', createdAt: now - 4 * day }
    ],
    materials: [
      { id: 1, code: 'MAT-001', name: 'P20模具钢', specification: '200×300×50mm', unit: '块', currentStock: 24, safetyStock: 10 },
      { id: 2, code: 'MAT-002', name: '718H模具钢', specification: '250×400×60mm', unit: '块', currentStock: 7, safetyStock: 10 },
      { id: 3, code: 'MAT-003', name: 'S136H镜面钢', specification: '300×500×80mm', unit: '块', currentStock: 18, safetyStock: 8 },
      { id: 4, code: 'MAT-004', name: '精密导柱', specification: 'Φ30×200mm', unit: '根', currentStock: 56, safetyStock: 20 },
      { id: 5, code: 'MAT-005', name: '自润滑导套', specification: 'Φ30×50mm', unit: '个', currentStock: 110, safetyStock: 30 },
      { id: 6, code: 'MAT-006', name: '氮气弹簧', specification: 'Φ50×80mm', unit: '个', currentStock: 8, safetyStock: 20 },
      { id: 7, code: 'MAT-007', name: 'SKD61顶针', specification: 'Φ10×200mm', unit: '根', currentStock: 42, safetyStock: 30 },
      { id: 8, code: 'MAT-008', name: '高温模具润滑脂', specification: '5kg/桶', unit: '桶', currentStock: 6, safetyStock: 5 }
    ],
    transactions: [
      { id: 1, materialId: 1, materialCode: 'MAT-001', materialName: 'P20模具钢', type: 'IN', quantity: 10, beforeStock: 14, afterStock: 24, remark: '月度采购补库', createdAt: now - 3 * day },
      { id: 2, materialId: 2, materialCode: 'MAT-002', materialName: '718H模具钢', type: 'OUT', quantity: 5, beforeStock: 12, afterStock: 7, remark: 'MD-2026-001 领料', createdAt: now - 2 * day },
      { id: 3, materialId: 6, materialCode: 'MAT-006', materialName: '氮气弹簧', type: 'OUT', quantity: 12, beforeStock: 20, afterStock: 8, remark: '组装车间领用', createdAt: now - 1 * day },
      { id: 4, materialId: 4, materialCode: 'MAT-004', materialName: '精密导柱', type: 'IN', quantity: 20, beforeStock: 36, afterStock: 56, remark: '标准件入库', createdAt: now - 18 * hour },
      { id: 5, materialId: 7, materialCode: 'MAT-007', materialName: 'SKD61顶针', type: 'OUT', quantity: 8, beforeStock: 50, afterStock: 42, remark: 'MD-2026-004 返修领料', createdAt: now - 8 * hour },
      { id: 6, materialId: 8, materialCode: 'MAT-008', materialName: '高温模具润滑脂', type: 'OUT', quantity: 2, beforeStock: 8, afterStock: 6, remark: '试模组领用', createdAt: now - 3 * hour }
    ]
  }
}

function loadState() {
  try {
    const raw = localStorage.getItem(STORAGE_KEY)
    if (raw) {
      return JSON.parse(raw)
    }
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
  const processing = list.filter(p => normalizeProcessStatus(p.status) === 'PROCESSING').length

  mold.progress = total === 0 ? 0 : Math.round((completed * 100) / total)
  if (total > 0 && completed === total) {
    mold.status = 'COMPLETED'
    if (!mold.startProductionTime) mold.startProductionTime = Date.now()
    if (!mold.completionTime) mold.completionTime = Date.now()
  } else if (completed > 0 || processing > 0) {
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
      priority: Number(data.priority) || 1,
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

export const processMock = {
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
    const item = {
      id: state.nextId.process++,
      moldId: Number(data.moldId),
      name: data.name,
      moduleType: normalizeModuleType(data.moduleType),
      operator: data.operator || '',
      status: normalizeProcessStatus(data.status || 'PENDING'),
      startTime: null,
      endTime: null
    }
    if (item.status === 'PROCESSING') item.startTime = Date.now()
    if (item.status === 'COMPLETED') {
      item.startTime = Date.now()
      item.endTime = Date.now()
    }
    state.processes.push(item)
    recalculateMold(state, item.moldId)
    saveState(state)
    return clone(item)
  },
  update(id, data) {
    const state = loadState()
    const item = state.processes.find(p => p.id === Number(id))
    if (!item) throw new Error(`工序不存在，id: ${id}`)
    item.name = data.name
    item.moduleType = normalizeModuleType(data.moduleType)
    item.operator = data.operator || ''
    if (data.status && normalizeProcessStatus(data.status) !== item.status) {
      item.status = normalizeProcessStatus(data.status)
      if (item.status === 'PENDING') {
        item.startTime = null
        item.endTime = null
      } else if (item.status === 'PROCESSING') {
        item.startTime = item.startTime || Date.now()
        item.endTime = null
      } else if (item.status === 'COMPLETED') {
        item.startTime = item.startTime || Date.now()
        item.endTime = Date.now()
      }
    }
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
    item.status = 'COMPLETED'
    item.endTime = Date.now()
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
    item.currentStock = after
    state.transactions.unshift({
      id: state.nextId.transaction++,
      materialId: item.id,
      materialCode: item.code,
      materialName: item.name,
      type: 'IN',
      quantity: qty,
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
    const after = before - qty
    item.currentStock = after
    state.transactions.unshift({
      id: state.nextId.transaction++,
      materialId: item.id,
      materialCode: item.code,
      materialName: item.name,
      type: 'OUT',
      quantity: qty,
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
  }
}

export const authMock = {
  login({ username, password }) {
    const state = loadState()
    const users = state.users || createSeedState().users
    const found = users.find(u => u.username === username && u.password === password)
    if (!found) {
      throw new Error('用户名或密码错误')
    }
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
    const parts = token.split('-')
    const id = Number(parts[2])
    const found = users.find(u => u.id === id) || users[0]
    return { id: found.id, username: found.username, fullName: found.fullName, role: found.role }
  }
}
