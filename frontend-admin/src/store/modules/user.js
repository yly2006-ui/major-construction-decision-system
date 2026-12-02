import router from '@/router'
import cache from '@/plugins/cache'
import { ElMessageBox, ElMessage, } from 'element-plus'
import { login, logout, getInfo } from '@/api/login'
import { getToken, setToken, removeToken } from '@/utils/auth'
import { isHttp, isEmpty } from "@/utils/validate"
import useLockStore from '@/store/modules/lock'
import defAva from '@/assets/images/profile.jpg'

/**
 * ★ 2026-10-10：「安全提示 → 确定去改密」跳转失败的可观测性兜底。
 *   之前的 `.catch(() => {})` 会把**一切**异常静默吞掉 —— 实测某 dev 会话里
 *   vite 预构建缓存不一致（vue-cropper chunk 断裂）导致 push 抛
 *   `TypeError: isFunction2 is not a function`，导航无声中止，
 *   用户点「确定」毫无反应，控制台也一片干净，极难排查。
 *   现在只静默「用户主动取消」两种拒绝值，其余一律报出来。
 */
function jumpToResetPwdFailed(err) {
  if (err === 'cancel' || err === 'close') return
  console.error('[安全提示] 跳转修改密码页失败：', err)
  ElMessage.error('跳转修改密码页失败，请刷新页面后重试；若反复出现请联系管理员')
}

const useUserStore = defineStore(
  'user',
  {
    state: () => ({
      token: getToken(),
      id: '',
      name: '',
      nickName: '',
      avatar: '',
      roles: [],
      permissions: [],
      /**
       * 所属部门ID（sys_dept.dept_id）。
       * ★ 学院管理员的「本院」范围靠它判定：org_college.dept_id ↔ sys_dept.dept_id，
       *   经 `views/major/index.vue` 反查出 collegeId 后锁定专业台账的数据范围。
       *   教务处/校领导同样有 deptId，但**不参与**该收敛（见该页 `isCollegeAdmin` 判断）。
       */
      deptId: null
    }),
    actions: {
      // 登录
      login(userInfo) {
        const username = userInfo.username.trim()
        const password = userInfo.password
        const code = userInfo.code
        const uuid = userInfo.uuid
        return new Promise((resolve, reject) => {
          login(username, password, code, uuid).then(res => {
            setToken(res.token)
            this.token = res.token
            useLockStore().unlockScreen()
            resolve()
          }).catch(error => {
            reject(error)
          })
        })
      },
      // 获取用户信息
      getInfo() {
        return new Promise((resolve, reject) => {
          getInfo().then(res => {
            const user = res.user
            let avatar = user.avatar || ""
            if (!isHttp(avatar)) {
              avatar = (isEmpty(avatar)) ? defAva : import.meta.env.VITE_APP_BASE_API + avatar
            }
            if (res.roles && res.roles.length > 0) { // 验证返回的roles是否是一个非空数组
              this.roles = res.roles
              this.permissions = res.permissions
            } else {
              this.roles = ['ROLE_DEFAULT']
            }
            this.id = user.userId
            this.name = user.userName
            this.nickName = user.nickName
            this.avatar = avatar
            // 学院范围判定用；缺失时为 null（页面据此降级，不臆造学院）
            this.deptId = user.deptId ?? null
            cache.session.set('pwrChrtype', res.pwdChrtype)
            /* 初始密码提示 */
            if(res.isDefaultModifyPwd) {
              ElMessageBox.confirm('您的密码还是初始密码，请修改密码！',  '安全提示', {  confirmButtonText: '确定',  cancelButtonText: '取消',  type: 'warning' }).then(() => {
                router.push({ name: 'UserProfile', params: { activeTab: 'resetPwd' } })
              }).catch(jumpToResetPwdFailed)
            }
            /* 过期密码提示 */
            if(!res.isDefaultModifyPwd && res.isPasswordExpired) {
              ElMessageBox.confirm('您的密码已过期，请尽快修改密码！',  '安全提示', {  confirmButtonText: '确定',  cancelButtonText: '取消',  type: 'warning' }).then(() => {
                router.push({ name: 'UserProfile', params: { activeTab: 'resetPwd' } })
              }).catch(jumpToResetPwdFailed)
            }
            resolve(res)
          }).catch(error => {
            reject(error)
          })
        })
      },
      // 退出系统
      logOut() {
        return new Promise((resolve, reject) => {
        logout(this.token).then(() => {
          this.token = ''
          this.roles = []
          this.permissions = []
          this.deptId = null
          removeToken()
          resolve()
        }).catch(error => {
            reject(error)
          })
        })
      }
    }
  })

export default useUserStore
