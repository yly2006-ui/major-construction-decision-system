import useDictStore from '@/store/modules/dict'
import { getDicts } from '@/api/system/dict/data'
import { DICT_LABEL_FALLBACK } from '@/utils/voDictLabel'
import { reactive, toRefs } from 'vue'

/**
 * 获取字典数据
 */
export function useDict(...args) {
  // 本轮已发过请求的字典类型：兜底表命中时先给值，接口回包再覆盖。
  // ★ 独立于 store 缓存，避免「接口空/失败 → [] 写死进 store → 全会话不重试」。
  // ★ 必须是 reactive（不能是普通对象）：toRefs(普通对象) 产出的 ref 读属性不 track，
  //   接口异步回包后再赋值无法触发下游 computed 重算 → 刷新后首次进页面下拉恒为空。
  const bootstrapped = reactive({})

  return (() => {
    args.forEach((dictType) => {
      const dicts = useDictStore().getDict(dictType)
      // ★ 只认**非空**缓存：空数组视为「上次没取到」，允许重试。
      //   旧写法 `if (dicts)` 会把 [] 当有效缓存，导致该字段本会话永远是空列表。
      if (dicts && dicts.length) {
        bootstrapped[dictType] = dicts
        return
      }
      // 接口未回来之前，先用静态兜底表把标签垫上，避免英文码/裸值直接上屏；
      // 接口成功回来后下面 .then 会覆盖掉这份临时值。
      const seeded = fallbackItems(dictType)
      bootstrapped[dictType] = seeded
      getDicts(dictType)
        .then(resp => {
          const items = (resp.data || []).map(p => ({ label: p.dictLabel, value: p.dictValue, elTagType: p.listClass, elTagClass: p.cssClass }))
          // ★ 接口返回空值时保留兜底，不要把页面打回空白
          if (!items.length && seeded.length) return
          bootstrapped[dictType] = items
          useDictStore().setDict(dictType, items)
        })
        .catch(() => {
          // 网络失败 / 403：保留兜底值，且不写 store → 下次进页面还会重试
        })
    })
    return toRefs(bootstrapped)
  })()
}

/**
 * 静态兜底表 → useDict 的 item 形态（{ label, value }）。
 * 仅当 `utils/voDictLabel.js` 里登记过该 dictType 时才有值时，才垫返回。
 */
function fallbackItems(dictType) {
  const table = DICT_LABEL_FALLBACK[dictType]
  if (!table) return []
  return Object.keys(table).map(value => ({ label: table[value], value }))
}
