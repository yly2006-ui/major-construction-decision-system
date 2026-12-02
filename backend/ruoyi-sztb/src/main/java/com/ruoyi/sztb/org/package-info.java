/**
 * 01 组织与主数据（A 线，12 张表）
 *
 * org_college / org_major / dim_gb_industry / dim_industry_chain / dim_chain_link
 * dim_chain_apply / dim_sample_enterprise / dim_enterprise_chain / dim_course
 * dim_capability_point / dim_indicator / dim_anchor_scale
 *
 * 核心规则：major_status（在招/暂停/撤销）与 eval_flag（是否参评）语义区分——暂停招生 ≠ 不建档；
 * 专业发起新增链经审批后落地 dim_industry_chain 一行；链名唯一（chain_name, gb_code）；
 * 企业库 uscc 唯一、全校共享一份，专业可申报入库（source_type=apply）；
 * 能力点由专业负责人自主填写；锚点量表版本化（新增档位 = 新版本行）；
 * 全库不建物理外键，靠 BaseRefCheckService 服务层校验兜底。
 *
 * @author ocy
 */
package com.ruoyi.sztb.org;
