 /**
 * v-hasRole 角色权限处理
 * Copyright (c) 2019 ruoyi
 */
import useUserStore from '@/store/modules/user'
import { markPermissionDenied } from './denied'

export default {
  mounted(el, binding, vnode) {
    const { value } = binding
    const super_admin = "admin"
    const roles = useUserStore().roles

    if (value && value instanceof Array && value.length > 0) {
      const roleFlag = value

      const hasRole = roles.some(role => {
        return super_admin === role || roleFlag.includes(role)
      })

      if (!hasRole) {
        // ★ 只隐藏、不摘 DOM —— 摘节点会打坏 Vue 的补丁锚点（详见 ./denied.js 顶部说明）
        markPermissionDenied(el)
      }
    } else {
      throw new Error(`请设置角色权限标签值`)
    }
  }
}
