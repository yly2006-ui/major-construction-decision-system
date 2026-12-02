 /**
 * v-hasPermi 操作权限处理
 * Copyright (c) 2019 ruoyi
 */
import useUserStore from '@/store/modules/user'
import { markPermissionDenied } from './denied'

export default {
  mounted(el, binding, vnode) {
    const { value } = binding
    const all_permission = "*:*:*"
    const permissions = useUserStore().permissions

    if (value && value instanceof Array && value.length > 0) {
      const permissionFlag = value

      const hasPermissions = permissions.some(permission => {
        return all_permission === permission || permissionFlag.includes(permission)
      })

      if (!hasPermissions) {
        // ★ 只隐藏、不摘 DOM —— 摘节点会打坏 Vue 的补丁锚点（详见 ./denied.js 顶部说明）
        markPermissionDenied(el)
      }
    } else {
      throw new Error(`请设置操作权限标签值`)
    }
  }
}
