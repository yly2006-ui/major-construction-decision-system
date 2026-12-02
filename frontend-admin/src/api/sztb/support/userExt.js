import request from '@/utils/request'

/**
 * 账号绑定专业 / 学院 sys_user_ext（跨模块支撑）
 *
 * 用户管理页（若依 /system/user）给专业负责人账号绑「归属专业」用。
 * sys_user_ext（college_id / major_id）同时是 A 线做行级数据隔离的依据：
 * 专业负责人（role_key = major_leader）登录后，册子台账按 sys_user_ext.major_id 收窄，
 * 只看到自己那一份；院长 / 学院管理员按 college_id 收窄。
 *
 * ★ 2026-10-01 对齐后端真实契约（UserMajorBindController）：
 *   写 = POST /sztb/support/user/{userId}/major-bind，权限 sztb:userMajor:bind（教务处/超管）。
 *   - body 刻意只要 { majorId }：collegeId 由后端按 org_major.college_id 反推（冗余列、不参与判权，传了也不读）；
 *   - 首绑与改绑同一接口（sys_user_ext.user_id 是主键，天然 upsert），重复绑同一专业幂等成功；
 *   - 同事务自动补授 major_leader 角色，杜绝「有角色没绑定 → 判成 unrestricted → 全校可见」；
 *   - 该账号已有其他业务身份（评审专家 / 学院管理员等）时后端拒绝并说明，不覆盖既有绑定；
 *   - ★ 不提供解绑：major_id 置 null 会让账号变 unrestricted（提权），离职/离岗走若依停用。
 *   读 = GET /sztb/support/user-role/bindings（聚合列表每行带 collegeId/majorId/名称回填），
 *   弹窗回填走那份，本文件不提供读接口。
 *
 * 信封：B 线 R<T> → 取 res.data。
 */

/**
 * 绑定/改绑专业（专业负责人）
 *
 * @param {number} userId 用户ID（sys_user.user_id）
 * @param {number} majorId 专业ID（org_major.major_id，必填；学院由后端反推）
 * @returns {Promise} data: UserMajorBindVo { userId, userName, displayName, majorId, majorName, collegeId, collegeName, firstBind }
 */
export function bindUserMajor(userId, majorId) {
  return request({
    url: `/sztb/support/user/${userId}/major-bind`,
    method: 'post',
    data: { majorId }
  })
}

/**
 * 绑定/改绑学院（学院管理员）
 *
 * ★ 2026-10-10 新增，对齐后端真实契约（UserCollegeBindController）：
 *   写 = POST /sztb/support/user/{userId}/college-bind，权限 sztb:userCollege:bind（2104，教务处/超管）。
 *   与 bindUserMajor 是对称的写侧 —— 那个绑专业（限专业负责人），本接口绑学院（限学院管理员）。
 *
 *   - body **刻意只要 { collegeId }**：若依部门不收，由后端按 org_college.dept_id 反推，
 *     并**联动写 sys_user.dept_id**（本接口是唯一写部门的入口，故前端只选学院、不选部门）；
 *   - 除 sys_user_ext.college_id 外，首绑还会写 user_type='college_admin'，并同事务补授
 *     college_admin 角色 —— 杜绝「有 college_admin 角色 + college_id 为空」= 判 unrestricted 全校可见；
 *   - ★ 该账号已有其他业务身份（专业负责人 / 评审专家 / 教务处 / 校领导）时后端拒绝并说明，
 *     不覆盖既有绑定（user_type 是白名单，库外的值如 'staff' 同样被拒）；
 *   - 幂等：重复绑同一学院返回 200（firstBind=false），不产生变更、不记审计；
 *   - ★ 解绑走配套的 unbindUserCollege（2026-10-11 起后端已提供）：成套回收归属与角色，
 *     不再是过去的「不提供解绑，离职走停用」。
 *
 * 返回带 deptId / deptName —— 本接口联动改了部门，调用方要拿它把「部门」那一格回填。
 *
 * @param {number} userId 用户ID（sys_user.user_id）
 * @param {number} collegeId 学院ID（org_college.college_id，必填；若依部门由后端反推）
 * @returns {Promise} data: UserCollegeBindVo { userId, userName, displayName, collegeId, collegeName, deptId, deptName, firstBind }
 */
export function bindUserCollege(userId, collegeId) {
  return request({
    url: `/sztb/support/user/${userId}/college-bind`,
    method: 'post',
    data: { collegeId }
  })
}

/**
 * 解除学院绑定（学院管理员）—— bindUserCollege 的逆向动作
 *
 * ★ 2026-10-11 新增，对齐后端 UserCollegeBindController#unbindCollege：
 *   POST /sztb/support/user/{userId}/college-unbind，权限与绑定同码 sztb:userCollege:bind。
 *
 *   为什么敢提供解绑了（当初的顾虑是「college_id 置空 = 全校可见的提权」）：
 *   后端在一个事务里**成套回收**四处 ——
 *   ① sys_user_ext.college_id 置空、user_type 回落 'staff'（该列 NOT NULL，无身份即 staff）；
 *   ② 还原 sys_user.dept_id 到部门树根节点（与绑定时联动写部门对称，否则用户页还按部门把他算在学院里）；
 *   ③ 回收 college_admin 角色（关键：没角色的账号进不了业务页面，unrestricted 对它不可达）；
 *   ④ 清掉 org_college.dean_user_id 指向该账号的残留引用（可能不止一个学院）。
 *   只清归属不收角色 = 提权；只收角色不清归属 = 学院页还挂着他的名字 —— 都不可取，故成套。
 *
 *   - 幂等：账号本就未绑定/未持角色时返回 200（unbound=false），不产生变更、不记审计；
 *   - 已停用账号也允许解绑（「先停用再清理」是合法路径）；
 *   - 该账号是专业负责人/评审专家等其他业务身份时后端拒绝，错误信息原样透出；
 *   - 解绑后该账号需重新登录，旧会话的菜单/数据范围才会消失（调用方提示里带上这句）。
 *
 * @param {number} userId 用户ID（sys_user.user_id）
 * @returns {Promise} data: UserCollegeBindVo { userId, userName, displayName, collegeId: null, unbound }
 */
export function unbindUserCollege(userId) {
  return request({
    url: `/sztb/support/user/${userId}/college-unbind`,
    method: 'post'
  })
}
