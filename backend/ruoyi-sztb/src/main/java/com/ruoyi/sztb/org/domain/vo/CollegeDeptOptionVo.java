package com.ruoyi.sztb.org.domain.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 学院映射部门下拉项视图对象（模块 01 · 学院新增/修改表单的「部门ID」下拉）
 *
 * <p>只出 id 与部门名两个字段：下拉里要显示的就是部门名，其余（ancestors/leader/status 等）
 * 前端用不上，整表下发纯属浪费带宽。
 *
 * <p><b>候选口径</b>：未删除（del_flag='0'）、排除树根（parent_id=0）与「专家库」的 sys_dept。
 * 排除树根是因为学院只能挂到某个子部门上——新增学院时自动建的映射部门就挂在树根<b>下</b>，
 * 树根本身不是学院；排除「专家库」是因为那是专家账号的落位部门，与学院映射无关。
 *
 * <p>因为树根被排除了，本列表是<b>平铺</b>的，不带 parentId —— 拿它直接渲染成树会因为
 * 父节点缺失而断层。要用树请另说，届时得把树根一并下发。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "学院映射部门下拉项")
public class CollegeDeptOptionVo
{
    /** 部门ID（sys_dept.dept_id，写入 org_college.dept_id） */
    @Schema(description = "部门ID（sys_dept.dept_id），写入 org_college.dept_id", example = "200")
    private Long deptId;

    /** 部门名称 */
    @Schema(description = "部门名称", example = "计算机与信息工程学院")
    private String deptName;
}
