/*
 Navicat Premium Dump SQL

 Source Server         : 本机
 Source Server Type    : MySQL
 Source Server Version : 80046 (8.0.46)
 Source Host           : localhost:3306
 Source Schema         : srm

 Target Server Type    : MySQL
 Target Server Version : 80046 (8.0.46)
 File Encoding         : 65001

 Date: 02/12/2026 11:10:38
*/

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

-- ----------------------------
-- Table structure for ai_message
-- ----------------------------
DROP TABLE IF EXISTS `ai_message`;
CREATE TABLE `ai_message`  (
  `message_id` bigint NOT NULL AUTO_INCREMENT COMMENT '消息ID',
  `session_id` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '所属会话',
  `user_id` int NOT NULL COMMENT '所属用户(便于按人清理)',
  `role` varchar(16) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '角色: user/assistant',
  `content` mediumtext CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '消息正文(Markdown)',
  `trace` json NULL COMMENT '本轮智能体调度与工具调用轨迹',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`message_id`) USING BTREE,
  INDEX `idx_session`(`session_id` ASC, `message_id` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 43 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_bin COMMENT = 'AI对话消息' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Records of ai_message
-- ----------------------------
INSERT INTO `ai_message` VALUES (39, '28f87e0f57be4f049a31245ec72433d0', 1, 'user', '统计各供应商今年订单金额前三', 'null', '2026-12-02 10:16:56');
INSERT INTO `ai_message` VALUES (40, '28f87e0f57be4f049a31245ec72433d0', 1, 'assistant', '要统计各供应商今年订单金额前三，还需要您先确认“今年”的具体起止日期。请给出日期范围（例如 2026-01-01 到 2026-12-31），我再按订单含税总金额统计前三名供应商。', '{\"events\": [{\"type\": \"route\", \"agent\": \"analysis\", \"label\": \"数据分析专家\", \"reason\": \"用户要按供应商统计今年订单金额排名前三，属于汇总排名类问题，派给数据分析专家。\"}, {\"type\": \"route\", \"agent\": \"respond\", \"label\": \"答复汇总\", \"reason\": \"缺少统计时间范围，需请用户补充“今年”的具体起止日期后再派数据分析专家统计\"}]}', '2026-12-02 10:17:00');
INSERT INTO `ai_message` VALUES (41, '28f87e0f57be4f049a31245ec72433d0', 1, 'user', '2026-01-01 到 2026-12-31', 'null', '2026-12-02 10:17:07');
INSERT INTO `ai_message` VALUES (42, '28f87e0f57be4f049a31245ec72433d0', 1, 'assistant', '2026-01-01 至 2026-12-31 期间，订单金额最高的是苏州华辰电子材料有限公司，金额为 13300.00 元；第二名是惠州市鑫源线材有限公司，金额为 30.00 元。符合条件的订单只有 2 条，因此没有第三名。\n\n| 名次 | 供应商 | 订单次数 | 订单金额（元） |\n|---|---|---|---|\n| 1 | 苏州华辰电子材料有限公司 | 1 | 13300.00 |\n| 2 | 惠州市鑫源线材有限公司 | 1 | 30.00 |\n\n统计口径说明：\n- 金额为订单含税总金额，不是中标金额，也不是已收货金额。\n- 本次统计基于筛选条件下最近 2 条订单（接口共 2 条），未触及 500 条上限，因此这 2 条就是该时间范围内的全部订单。\n- 这 2 条订单合计 13330.00 元。\n\n```chart\n{\"type\":\"bar\",\"title\":\"2026年各供应商订单金额（前二）\",\"unit\":\"元\",\"xAxis\":[\"苏州华辰电子材料有限公司\",\"惠州市鑫源线材有限公司\"],\"series\":[{\"name\":\"订单金额\",\"data\":[13300.00,30.00]}]}\n```', '{\"events\": [{\"type\": \"route\", \"agent\": \"analysis\", \"label\": \"数据分析专家\", \"reason\": \"用户要按供应商统计2026年订单金额排名前三，属于汇总排名类问题，派给数据分析专家。\"}, {\"args\": {\"topN\": 3, \"createTimeTo\": \"2026-12-31\", \"createTimeFrom\": \"2026-01-01\"}, \"name\": \"summarize_order_amount\", \"type\": \"tool_start\", \"label\": \"订单金额汇总\"}, {\"ok\": true, \"name\": \"summarize_order_amount\", \"type\": \"tool_end\", \"summary\": \"{\\\"basedOn\\\": \\\"按筛选条件统计最近 2 条订单(接口共 2 条)\\\", \\\"orderCount\\\": 2, \\\"totalAmount\\\": 13330.0, \\\"items\\\": [{\\\"supplierName\\\": \\\"苏州华辰电子材料有限公司\\\", \\\"orderCount\\\": 1, \\\"totalAmount\\\": 1330…\"}, {\"type\": \"route\", \"agent\": \"respond\", \"label\": \"答复汇总\", \"reason\": \"数据分析专家已给出各供应商今年订单金额排名结论，数据完整可直接答复用户，无需再派其他专家。\"}]}', '2026-12-02 10:17:13');

-- ----------------------------
-- Table structure for ai_pending_action
-- ----------------------------
DROP TABLE IF EXISTS `ai_pending_action`;
CREATE TABLE `ai_pending_action`  (
  `action_id` bigint NOT NULL AUTO_INCREMENT COMMENT '待确认动作ID',
  `session_id` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '所属会话',
  `user_id` int NOT NULL COMMENT '所属用户',
  `action_code` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '动作代码: 确认后要执行哪个写操作, 与写工具同名; 6种: submit_purchase_requirement提交采购申请/convert_requirement_to_inquiry申请转询价/publish_inquiry发布询价/award_inquiry询价定标/convert_inquiry_to_order询价转订单/submit_purchase_order提交采购订单',
  `title` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '确认卡片标题',
  `summary` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '一句话说明将影响什么',
  `params` json NOT NULL COMMENT '执行所需参数',
  `status` tinyint NOT NULL DEFAULT 0 COMMENT '0待确认/1已执行/2已取消/3执行失败',
  `result` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '执行结果摘要',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `handle_time` datetime NULL DEFAULT NULL COMMENT '确认或取消时间',
  PRIMARY KEY (`action_id`) USING BTREE,
  INDEX `idx_session_status`(`session_id` ASC, `status` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 11 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_bin COMMENT = 'AI待确认的写操作' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Records of ai_pending_action
-- ----------------------------

-- ----------------------------
-- Table structure for ai_session
-- ----------------------------
DROP TABLE IF EXISTS `ai_session`;
CREATE TABLE `ai_session`  (
  `session_id` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '会话ID(UUID,后端生成)',
  `user_id` int NOT NULL COMMENT '所属用户ID',
  `title` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL DEFAULT '' COMMENT '会话标题(取第一条提问前20字)',
  `last_message` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '最后一条消息摘要',
  `message_count` int NOT NULL DEFAULT 0 COMMENT '消息条数',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '最后活跃时间',
  PRIMARY KEY (`session_id`) USING BTREE,
  INDEX `idx_user_update`(`user_id` ASC, `update_time` DESC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_bin COMMENT = 'AI会话' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Records of ai_session
-- ----------------------------
INSERT INTO `ai_session` VALUES ('28f87e0f57be4f049a31245ec72433d0', 1, '统计各供应商今年订单金额前三', '2026-01-01 至 2026-12-31 期间，订单金额最高的是苏州华辰电子材料有限公司，金额为 13300.00 元；第二名是惠州市鑫源线材有限公司，金额为 30.00 元。符合条件的订单只有 2 条，因此没有第三名。\n\n| 名次 | 供应商 | 订单次数 | 订单金额（元） |\n|---|---|---|---|\n| 1 | 苏州华辰电子材料有限公司 | 1 | 13300.00 |\n| 2 | 惠州市鑫源线材有限公司 | 1 | 30.00 |\n\n统计口径说明：\n- 金额为订单含税总金额，不是', 4, '2026-12-02 10:16:56', '2026-12-02 10:17:13');

-- ----------------------------
-- Table structure for menu
-- ----------------------------
DROP TABLE IF EXISTS `menu`;
CREATE TABLE `menu`  (
  `menu_id` int NOT NULL AUTO_INCREMENT COMMENT '菜单ID',
  `menu_name` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '菜单名称',
  `parent_id` int NULL DEFAULT 0 COMMENT '父菜单ID',
  `menu_sort` int NOT NULL COMMENT '菜单排序',
  `path` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '路由地址',
  `component` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '组件路径',
  `menu_type` varchar(10) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '菜单类型(M目录 C菜单)',
  `icon` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '菜单图标',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`menu_id`) USING BTREE,
  UNIQUE INDEX `menu_id`(`menu_id` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 22 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_bin COMMENT = '菜单' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Records of menu
-- ----------------------------
INSERT INTO `menu` VALUES (1, '系统管理', 0, 99, 'system', NULL, 'M', '系统管理', '2026-01-25 17:48:15');
INSERT INTO `menu` VALUES (2, '用户管理', 1, 1, 'users', 'system/user/index', 'C', '用户管理', '2026-01-25 17:48:16');
INSERT INTO `menu` VALUES (3, '角色管理', 1, 2, 'role', 'system/role/index', 'C', '角色管理', '2026-01-26 17:23:54');
INSERT INTO `menu` VALUES (4, '菜单管理', 1, 3, 'menu', 'system/menu/index', 'C', '菜单管理', '2026-01-26 17:25:07');
INSERT INTO `menu` VALUES (5, '采购多Agent', 0, 1, 'index', 'ai/index', 'C', 'AI助手', '2026-01-28 20:01:23');
INSERT INTO `menu` VALUES (6, '供应商管理', 0, 2, 'supplier', NULL, 'M', '供应商管理', '2026-11-28 12:28:03');
INSERT INTO `menu` VALUES (7, '供应商档案', 6, 1, 'list', 'srm/supplier/index', 'C', '供应商档案', '2026-11-28 12:28:03');
INSERT INTO `menu` VALUES (8, '物料管理', 0, 3, 'material', NULL, 'M', '物料管理', '2026-11-28 17:08:19');
INSERT INTO `menu` VALUES (9, '物料分类', 8, 1, 'category', 'srm/materialCategory/index', 'C', '物料分类', '2026-11-28 17:08:19');
INSERT INTO `menu` VALUES (10, '物料档案', 8, 2, 'list', 'srm/material/index', 'C', '物料档案', '2026-11-28 20:47:37');
INSERT INTO `menu` VALUES (11, '价目表', 8, 3, 'price', 'srm/priceList/index', 'C', '价目表', '2026-11-29 15:03:24');
INSERT INTO `menu` VALUES (12, '采购寻源', 0, 4, 'source', NULL, 'M', '采购寻源', '2026-11-29 15:57:08');
INSERT INTO `menu` VALUES (13, '采购申请', 12, 1, 'requirement', 'srm/purchaseRequirement/index', 'C', '采购申请', '2026-11-29 15:57:08');
INSERT INTO `menu` VALUES (14, '询价管理', 12, 2, 'inquiry', 'srm/inquiry/index', 'C', '询价管理', '2026-11-29 17:27:24');
INSERT INTO `menu` VALUES (15, '合同管理', 0, 5, 'contract', NULL, 'M', '合同管理', '2026-11-30 13:36:40');
INSERT INTO `menu` VALUES (16, '合同台账', 15, 1, 'list', 'srm/contract/index', 'C', '合同台账', '2026-11-30 13:36:40');
INSERT INTO `menu` VALUES (17, '订单管理', 0, 6, 'order', NULL, 'M', '订单管理', '2026-11-30 15:03:26');
INSERT INTO `menu` VALUES (18, '采购订单', 17, 1, 'list', 'srm/order/index', 'C', '采购订单', '2026-11-30 15:03:26');
INSERT INTO `menu` VALUES (19, '收货管理', 0, 7, 'receipt', NULL, 'M', '收货管理', '2026-11-30 16:04:19');
INSERT INTO `menu` VALUES (20, '到货收货', 19, 1, 'list', 'srm/receipt/index', 'C', '到货收货', '2026-11-30 16:04:19');

-- ----------------------------
-- Table structure for role
-- ----------------------------
DROP TABLE IF EXISTS `role`;
CREATE TABLE `role`  (
  `role_id` int NOT NULL AUTO_INCREMENT COMMENT '角色ID',
  `role_name` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '角色名称',
  `role_sort` int NOT NULL COMMENT '显示排序',
  `remark` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT '' COMMENT '备注',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`role_id`) USING BTREE,
  UNIQUE INDEX `role_id`(`role_id` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 4 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_bin COMMENT = '角色' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Records of role
-- ----------------------------
INSERT INTO `role` VALUES (1, 'admin', 1, '超级管理员', '2026-01-22 17:41:30');
INSERT INTO `role` VALUES (2, 'user', 2, '普通用户', '2026-01-22 17:41:49');
INSERT INTO `role` VALUES (3, 'buyer', 3, '采购员', '2026-11-28 12:28:03');

-- ----------------------------
-- Table structure for role_menu
-- ----------------------------
DROP TABLE IF EXISTS `role_menu`;
CREATE TABLE `role_menu`  (
  `role_id` int NOT NULL COMMENT '角色ID',
  `menu_id` int NOT NULL COMMENT '菜单ID',
  INDEX `fk_role_menu_role`(`role_id` ASC) USING BTREE,
  INDEX `fk_role_menu_menu`(`menu_id` ASC) USING BTREE,
  CONSTRAINT `fk_role_menu_menu` FOREIGN KEY (`menu_id`) REFERENCES `menu` (`menu_id`) ON DELETE CASCADE ON UPDATE RESTRICT,
  CONSTRAINT `fk_role_menu_role` FOREIGN KEY (`role_id`) REFERENCES `role` (`role_id`) ON DELETE CASCADE ON UPDATE RESTRICT
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_bin COMMENT = '角色菜单关联' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Records of role_menu
-- ----------------------------
INSERT INTO `role_menu` VALUES (3, 5);
INSERT INTO `role_menu` VALUES (3, 6);
INSERT INTO `role_menu` VALUES (3, 7);
INSERT INTO `role_menu` VALUES (3, 8);
INSERT INTO `role_menu` VALUES (3, 9);
INSERT INTO `role_menu` VALUES (3, 10);
INSERT INTO `role_menu` VALUES (3, 11);
INSERT INTO `role_menu` VALUES (3, 12);
INSERT INTO `role_menu` VALUES (3, 13);
INSERT INTO `role_menu` VALUES (3, 14);
INSERT INTO `role_menu` VALUES (3, 15);
INSERT INTO `role_menu` VALUES (3, 16);
INSERT INTO `role_menu` VALUES (3, 17);
INSERT INTO `role_menu` VALUES (3, 18);
INSERT INTO `role_menu` VALUES (3, 19);
INSERT INTO `role_menu` VALUES (3, 20);

-- ----------------------------
-- Table structure for srm_contract
-- ----------------------------
DROP TABLE IF EXISTS `srm_contract`;
CREATE TABLE `srm_contract`  (
  `contract_id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `contract_no` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '合同单号，CT+yyyyMMdd+4位流水',
  `contract_name` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '合同名称',
  `supplier_id` bigint NOT NULL COMMENT '供应商ID，关联 srm_supplier.supplier_id',
  `supplier_code` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '供应商编码（快照）',
  `supplier_name` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '供应商名称（快照）',
  `buyer_id` bigint NOT NULL COMMENT '负责采购员，关联 user.user_id',
  `source_inquiry_id` bigint NULL DEFAULT NULL COMMENT '来源询价单ID，关联 srm_inquiry.inquiry_id',
  `source_inquiry_no` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '来源询价单号（快照）',
  `amount` decimal(18, 2) NOT NULL DEFAULT 0.00 COMMENT '合同含税总金额',
  `payment_terms` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '付款条款',
  `effective_date` date NOT NULL COMMENT '生效日期',
  `expire_date` date NOT NULL COMMENT '到期日期',
  `sign_date` date NULL DEFAULT NULL COMMENT '签署日期',
  `contract_file` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '合同文本路径',
  `status` varchar(16) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL DEFAULT 'DRAFT' COMMENT '状态：DRAFT/PENDING/SIGNING/EFFECTIVE/TERMINATED/CANCELLED',
  `audit_status` tinyint NOT NULL DEFAULT 0 COMMENT '审批状态：0待审批 1通过 2驳回',
  `audit_by` bigint NULL DEFAULT NULL COMMENT '审批人，关联 user.user_id',
  `audit_time` datetime NULL DEFAULT NULL COMMENT '审批时间',
  `audit_remark` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '审批意见',
  `terminate_reason` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '终止原因',
  `remark` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '备注',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`contract_id`) USING BTREE,
  UNIQUE INDEX `uk_contract_no`(`contract_no` ASC) USING BTREE,
  INDEX `idx_supplier`(`supplier_id` ASC) USING BTREE,
  INDEX `idx_buyer`(`buyer_id` ASC) USING BTREE,
  INDEX `idx_status`(`status` ASC) USING BTREE,
  INDEX `idx_source_inquiry`(`source_inquiry_id` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 6 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_bin COMMENT = '采购合同' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Records of srm_contract
-- ----------------------------
INSERT INTO `srm_contract` VALUES (4, 'CT202611300001', 'PR202611300001 询价采购合同', 2, 'SUP7b1d4f60', '苏州华辰电子材料有限公司', 1, 10, 'RFQ202611300001', 13300.00, '月结30天', '2026-11-30', '2027-11-30', '2026-11-30', '', 'EFFECTIVE', 1, 1, '2026-11-30 16:56:41', NULL, NULL, '', '2026-11-30 16:56:32');
INSERT INTO `srm_contract` VALUES (5, 'CT202612020001', '生产辅料采购询价采购合同', 8, 'SUP6b8d1c47', '惠州市鑫源线材有限公司', 1, 12, 'RFQ202612010002', 30.00, '月结30天', '2026-12-02', '2027-12-02', '2026-12-02', '/profile/upload/b7bf54b41fb4456ca373258a361ea37d_供应商信息.txt', 'EFFECTIVE', 1, 1, '2026-12-02 10:15:32', '通过', NULL, '', '2026-12-02 10:15:18');

-- ----------------------------
-- Table structure for srm_inquiry
-- ----------------------------
DROP TABLE IF EXISTS `srm_inquiry`;
CREATE TABLE `srm_inquiry`  (
  `inquiry_id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `inquiry_no` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '询价单号，RFQ+yyyyMMdd+4位流水',
  `title` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '询价标题',
  `requirement_id` bigint NULL DEFAULT NULL COMMENT '来源采购申请ID，关联 srm_purchase_requirement.requirement_id',
  `buyer_id` bigint NOT NULL COMMENT '采购员，关联 user.user_id',
  `deadline` datetime NOT NULL COMMENT '报价截止时间',
  `payment_terms` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '付款条件',
  `delivery_terms` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '交货要求',
  `status` varchar(16) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL DEFAULT 'DRAFT' COMMENT '状态：DRAFT/QUOTING/CLOSED_QUOTE/AWARDED/FAILED/CANCELLED',
  `invite_remark` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '邀请不足2家的原因',
  `fail_reason` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '流标原因',
  `cancel_reason` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '关闭原因',
  `remark` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '备注',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `award_quotation_id` bigint NULL DEFAULT NULL COMMENT '中标报价单ID，关联 srm_quotation.quotation_id',
  `award_supplier_id` bigint NULL DEFAULT NULL COMMENT '中标供应商ID',
  `award_supplier_code` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '中标供应商编码（快照）',
  `award_supplier_name` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '中标供应商名称（快照）',
  `award_total_amount` decimal(18, 2) NULL DEFAULT NULL COMMENT '中标金额（含税）',
  `award_reason` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '定标理由',
  `award_time` datetime NULL DEFAULT NULL COMMENT '定标时间',
  PRIMARY KEY (`inquiry_id`) USING BTREE,
  UNIQUE INDEX `uk_inquiry_no`(`inquiry_no` ASC) USING BTREE,
  INDEX `idx_status`(`status` ASC) USING BTREE,
  INDEX `idx_buyer`(`buyer_id` ASC) USING BTREE,
  INDEX `idx_requirement`(`requirement_id` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 13 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_bin COMMENT = '询价单' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Records of srm_inquiry
-- ----------------------------
INSERT INTO `srm_inquiry` VALUES (10, 'RFQ202611300001', 'PR202611300001 询价', 4, 1, '2026-12-01 18:00:00', '月结30天', '送货至工厂仓库', 'AWARDED', NULL, NULL, NULL, '', '2026-11-30 16:54:40', 6, 2, 'SUP7b1d4f60', '苏州华辰电子材料有限公司', 13300.00, '综合分最高', '2026-11-30 16:56:15');
INSERT INTO `srm_inquiry` VALUES (11, 'RFQ202612010001', '工具层自检询价', NULL, 1, '2026-12-04 15:51:35', '月结30天', '送货至工厂仓库', 'QUOTING', NULL, NULL, NULL, NULL, '2026-12-01 15:51:35', NULL, NULL, NULL, NULL, NULL, NULL, NULL);
INSERT INTO `srm_inquiry` VALUES (12, 'RFQ202612010002', '生产辅料采购询价', 5, 1, '2026-12-10 18:00:00', NULL, NULL, 'AWARDED', NULL, NULL, NULL, NULL, '2026-12-01 17:00:51', 7, 8, 'SUP6b8d1c47', '惠州市鑫源线材有限公司', 30.00, '综合得分最高', '2026-12-02 10:14:53');

-- ----------------------------
-- Table structure for srm_inquiry_item
-- ----------------------------
DROP TABLE IF EXISTS `srm_inquiry_item`;
CREATE TABLE `srm_inquiry_item`  (
  `item_id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `inquiry_id` bigint NOT NULL COMMENT '询价单ID',
  `requirement_item_id` bigint NULL DEFAULT NULL COMMENT '来源采购申请明细ID',
  `material_id` bigint NOT NULL COMMENT '物料ID，关联 srm_material.material_id',
  `material_code` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '物料编码（快照）',
  `material_name` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '物料名称（快照）',
  `spec` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '规格型号（快照）',
  `unit` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '单位（快照）',
  `quantity` decimal(18, 4) NOT NULL COMMENT '询价数量',
  `demand_date` date NOT NULL COMMENT '需求日期',
  `remark` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '备注',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`item_id`) USING BTREE,
  INDEX `idx_inquiry`(`inquiry_id` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 18 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_bin COMMENT = '询价明细' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Records of srm_inquiry_item
-- ----------------------------
INSERT INTO `srm_inquiry_item` VALUES (13, 10, 7, 70, 'MAT202611280070', '合格证标签', '60×40mm 铜版纸', '张', 1000.0000, '2026-12-06', '', '2026-11-30 16:54:40');
INSERT INTO `srm_inquiry_item` VALUES (14, 10, 8, 76, 'MAT202611280076', '工业清洗剂', '中性 25kg/桶', '桶', 100.0000, '2026-12-06', '', '2026-11-30 16:54:40');
INSERT INTO `srm_inquiry_item` VALUES (15, 11, NULL, 1, 'MAT202611280001', '六角螺栓', 'M4×10 304不锈钢', '个', 100.0000, '2026-12-15', '自检明细', '2026-12-01 15:51:35');
INSERT INTO `srm_inquiry_item` VALUES (16, 11, NULL, 4, 'MAT202611280004', '内六角螺钉', 'M5×16 12.9级', '个', 100.0000, '2026-12-15', '自检明细', '2026-12-01 15:51:35');
INSERT INTO `srm_inquiry_item` VALUES (17, 12, 9, 70, 'MAT202611280070', '合格证标签', '60×40mm 铜版纸', '张', 100.0000, '2026-12-20', '步骤24 图自检数据', '2026-12-01 17:00:51');

-- ----------------------------
-- Table structure for srm_inquiry_supplier
-- ----------------------------
DROP TABLE IF EXISTS `srm_inquiry_supplier`;
CREATE TABLE `srm_inquiry_supplier`  (
  `invite_id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `inquiry_id` bigint NOT NULL COMMENT '询价单ID',
  `supplier_id` bigint NOT NULL COMMENT '供应商ID，关联 srm_supplier.supplier_id',
  `supplier_code` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '供应商编码（快照）',
  `supplier_name` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '供应商名称（快照）',
  `quoted` tinyint NOT NULL DEFAULT 0 COMMENT '是否已报价：0未报价 1已报价',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`invite_id`) USING BTREE,
  UNIQUE INDEX `uk_inquiry_supplier`(`inquiry_id` ASC, `supplier_id` ASC) USING BTREE,
  INDEX `idx_inquiry`(`inquiry_id` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 21 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_bin COMMENT = '询价邀请供应商' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Records of srm_inquiry_supplier
-- ----------------------------
INSERT INTO `srm_inquiry_supplier` VALUES (4, 1, 1, 'SUP3f2a9c8e', '东莞市精工五金有限公司', 1, '2026-11-29 19:52:49');
INSERT INTO `srm_inquiry_supplier` VALUES (5, 1, 2, 'SUP7b1d4f60', '苏州华辰电子材料有限公司', 1, '2026-11-29 19:52:49');
INSERT INTO `srm_inquiry_supplier` VALUES (6, 2, 8, 'SUP6b8d1c47', '惠州市鑫源线材有限公司', 0, '2026-11-29 21:19:11');
INSERT INTO `srm_inquiry_supplier` VALUES (7, 4, 5, 'SUP5e7f2a93', '宁波市海天机械配件有限公司', 0, '2026-11-29 21:28:20');
INSERT INTO `srm_inquiry_supplier` VALUES (8, 4, 1, 'SUP3f2a9c8e', '东莞市精工五金有限公司', 0, '2026-11-29 21:28:20');
INSERT INTO `srm_inquiry_supplier` VALUES (9, 5, 8, 'SUP6b8d1c47', '惠州市鑫源线材有限公司', 1, '2026-11-29 21:49:22');
INSERT INTO `srm_inquiry_supplier` VALUES (10, 5, 3, 'SUP9a2e5c31', '深圳市恒达包装制品有限公司', 1, '2026-11-29 21:49:22');
INSERT INTO `srm_inquiry_supplier` VALUES (11, 9, 8, 'SUP6b8d1c47', '惠州市鑫源线材有限公司', 1, '2026-11-30 11:26:39');
INSERT INTO `srm_inquiry_supplier` VALUES (12, 9, 2, 'SUP7b1d4f60', '苏州华辰电子材料有限公司', 1, '2026-11-30 11:26:39');
INSERT INTO `srm_inquiry_supplier` VALUES (13, 10, 5, 'SUP5e7f2a93', '宁波市海天机械配件有限公司', 1, '2026-11-30 16:54:50');
INSERT INTO `srm_inquiry_supplier` VALUES (14, 10, 2, 'SUP7b1d4f60', '苏州华辰电子材料有限公司', 1, '2026-11-30 16:54:50');
INSERT INTO `srm_inquiry_supplier` VALUES (17, 11, 1, 'SUP3f2a9c8e', '东莞市精工五金有限公司', 0, '2026-12-01 15:51:56');
INSERT INTO `srm_inquiry_supplier` VALUES (18, 11, 2, 'SUP7b1d4f60', '苏州华辰电子材料有限公司', 0, '2026-12-01 15:51:56');
INSERT INTO `srm_inquiry_supplier` VALUES (19, 12, 8, 'SUP6b8d1c47', '惠州市鑫源线材有限公司', 1, '2026-12-02 10:13:25');
INSERT INTO `srm_inquiry_supplier` VALUES (20, 12, 2, 'SUP7b1d4f60', '苏州华辰电子材料有限公司', 1, '2026-12-02 10:13:25');

-- ----------------------------
-- Table structure for srm_material
-- ----------------------------
DROP TABLE IF EXISTS `srm_material`;
CREATE TABLE `srm_material`  (
  `material_id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `material_code` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '物料编码，规则 MAT+yyyyMMdd+短UUID',
  `material_name` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '物料名称',
  `spec` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '规格型号',
  `unit` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '单位',
  `category_id` bigint NOT NULL COMMENT '物料分类，关联 srm_material_category.material_category_id',
  `is_key_material` tinyint NOT NULL DEFAULT 0 COMMENT '是否关键件：1 是 / 0 否',
  `default_tax_rate` decimal(6, 2) NOT NULL DEFAULT 13.00 COMMENT '默认税率（百分比）',
  `inspect_requirement` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '检验要求，关键件必填',
  `remark` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '备注',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`material_id`) USING BTREE,
  UNIQUE INDEX `uk_material_code`(`material_code` ASC) USING BTREE,
  INDEX `idx_category`(`category_id` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 130 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_bin COMMENT = '物料档案表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Records of srm_material
-- ----------------------------
INSERT INTO `srm_material` VALUES (1, 'MAT202611280001', '六角螺栓', 'M4×10 304不锈钢', '个', 20, 0, 13.00, NULL, NULL, '2026-11-28 20:47:37');
INSERT INTO `srm_material` VALUES (2, 'MAT202611280002', '六角螺栓', 'M6×20 304不锈钢', '个', 20, 1, 13.00, '每批次附材质证明，螺纹通止规抽检', NULL, '2026-11-28 20:47:37');
INSERT INTO `srm_material` VALUES (3, 'MAT202611280003', '六角螺栓', 'M8×30 8.8级', '个', 20, 1, 13.00, '硬度与扭矩抽检', NULL, '2026-11-28 20:47:37');
INSERT INTO `srm_material` VALUES (4, 'MAT202611280004', '内六角螺钉', 'M5×16 12.9级', '个', 20, 1, 13.00, '硬度与扭矩抽检', NULL, '2026-11-28 20:47:37');
INSERT INTO `srm_material` VALUES (5, 'MAT202611280005', '内六角螺钉', 'M6×25 12.9级', '个', 20, 1, 13.00, '硬度与扭矩抽检', NULL, '2026-11-28 20:47:37');
INSERT INTO `srm_material` VALUES (6, 'MAT202611280006', '盘头螺钉', 'M3×8 304不锈钢', '个', 20, 0, 13.00, NULL, NULL, '2026-11-28 20:47:37');
INSERT INTO `srm_material` VALUES (7, 'MAT202611280007', '自攻螺钉', 'ST4.2×16 碳钢镀锌', '个', 20, 0, 13.00, NULL, NULL, '2026-11-28 20:47:37');
INSERT INTO `srm_material` VALUES (8, 'MAT202611280008', '沉头螺钉', 'M5×20 304不锈钢', '个', 20, 0, 13.00, NULL, NULL, '2026-11-28 20:47:37');
INSERT INTO `srm_material` VALUES (9, 'MAT202611280009', '六角螺母', 'M4 304不锈钢', '个', 21, 0, 13.00, NULL, NULL, '2026-11-28 20:47:37');
INSERT INTO `srm_material` VALUES (10, 'MAT202611280010', '六角螺母', 'M6 304不锈钢', '个', 21, 1, 13.00, '螺纹通止规全检', NULL, '2026-11-28 20:47:37');
INSERT INTO `srm_material` VALUES (11, 'MAT202611280011', '尼龙锁紧螺母', 'M8 碳钢镀锌', '个', 21, 1, 13.00, '锁紧力矩抽检', NULL, '2026-11-28 20:47:37');
INSERT INTO `srm_material` VALUES (12, 'MAT202611280012', '法兰螺母', 'M10 碳钢镀锌', '个', 21, 0, 13.00, NULL, NULL, '2026-11-28 20:47:37');
INSERT INTO `srm_material` VALUES (13, 'MAT202611280013', '平垫片', 'M4 304不锈钢', '个', 22, 0, 13.00, NULL, NULL, '2026-11-28 20:47:37');
INSERT INTO `srm_material` VALUES (14, 'MAT202611280014', '平垫片', 'M6 304不锈钢', '个', 22, 0, 13.00, NULL, NULL, '2026-11-28 20:47:37');
INSERT INTO `srm_material` VALUES (15, 'MAT202611280015', '弹簧垫圈', 'M6 65Mn', '个', 22, 0, 13.00, NULL, NULL, '2026-11-28 20:47:37');
INSERT INTO `srm_material` VALUES (16, 'MAT202611280016', '大平垫', 'M8 碳钢镀锌', '个', 22, 0, 13.00, NULL, NULL, '2026-11-28 20:47:37');
INSERT INTO `srm_material` VALUES (17, 'MAT202611280017', '1U机箱外壳', '1.2mm 冷轧钢板 喷粉', '件', 23, 1, 13.00, '首件检验 + 尺寸全检', NULL, '2026-11-28 20:47:37');
INSERT INTO `srm_material` VALUES (18, 'MAT202611280018', '2U机箱外壳', '1.5mm 冷轧钢板 喷粉', '件', 23, 1, 13.00, '首件检验 + 尺寸全检', NULL, '2026-11-28 20:47:37');
INSERT INTO `srm_material` VALUES (19, 'MAT202611280019', '电源外壳', '1.0mm 镀锌钢板', '件', 23, 1, 13.00, '尺寸抽检 + 盐雾测试', NULL, '2026-11-28 20:47:37');
INSERT INTO `srm_material` VALUES (20, 'MAT202611280020', '控制盒外壳', 'ABS 阻燃 V0', '件', 23, 0, 13.00, NULL, NULL, '2026-11-28 20:47:37');
INSERT INTO `srm_material` VALUES (21, 'MAT202611280021', 'L型安装支架', '1.2mm 冷轧钢板', '件', 24, 1, 13.00, '尺寸抽检 + 盐雾测试', NULL, '2026-11-28 20:47:37');
INSERT INTO `srm_material` VALUES (22, 'MAT202611280022', 'U型固定支架', '1.5mm 冷轧钢板', '件', 24, 0, 13.00, NULL, NULL, '2026-11-28 20:47:37');
INSERT INTO `srm_material` VALUES (23, 'MAT202611280023', '传感器安装板', '2.0mm 铝板', '件', 24, 0, 13.00, NULL, NULL, '2026-11-28 20:47:37');
INSERT INTO `srm_material` VALUES (24, 'MAT202611280024', '铝铸件壳体', 'ADC12 压铸', '件', 25, 1, 13.00, 'X光探伤 + 气密性检验', NULL, '2026-11-28 20:47:37');
INSERT INTO `srm_material` VALUES (25, 'MAT202611280025', '铝铸端盖', 'A356 重力铸造', '件', 25, 1, 13.00, 'X光探伤 + 尺寸全检', NULL, '2026-11-28 20:47:37');
INSERT INTO `srm_material` VALUES (26, 'MAT202611280026', '铝压铸散热器', 'ADC12 鳍片式', '件', 25, 0, 13.00, NULL, NULL, '2026-11-28 20:47:37');
INSERT INTO `srm_material` VALUES (27, 'MAT202611280027', '压缩弹簧', '线径1.0 外径10 长30', '个', 26, 0, 13.00, NULL, NULL, '2026-11-28 20:47:37');
INSERT INTO `srm_material` VALUES (28, 'MAT202611280028', '压缩弹簧', '线径1.5 外径15 长40', '个', 26, 0, 13.00, NULL, NULL, '2026-11-28 20:47:37');
INSERT INTO `srm_material` VALUES (29, 'MAT202611280029', '拉伸弹簧', '线径0.8 外径8 长25', '个', 27, 0, 13.00, NULL, NULL, '2026-11-28 20:47:37');
INSERT INTO `srm_material` VALUES (30, 'MAT202611280030', '拉伸弹簧', '线径1.2 外径12 长35', '个', 27, 0, 13.00, NULL, NULL, '2026-11-28 20:47:37');
INSERT INTO `srm_material` VALUES (31, 'MAT202611280031', '贴片电阻', '0603 10kΩ ±1%', '个', 28, 1, 13.00, '来料抽检 AQL 0.65', NULL, '2026-11-28 20:47:37');
INSERT INTO `srm_material` VALUES (32, 'MAT202611280032', '贴片电阻', '0603 1kΩ ±1%', '个', 28, 0, 13.00, NULL, NULL, '2026-11-28 20:47:37');
INSERT INTO `srm_material` VALUES (33, 'MAT202611280033', '贴片电阻', '0805 100Ω ±5%', '个', 28, 0, 13.00, NULL, NULL, '2026-11-28 20:47:37');
INSERT INTO `srm_material` VALUES (34, 'MAT202611280034', '贴片电阻', '1206 0Ω ±1%', '个', 28, 0, 13.00, NULL, NULL, '2026-11-28 20:47:37');
INSERT INTO `srm_material` VALUES (35, 'MAT202611280035', '采样电阻', '2512 0.05Ω ±1%', '个', 28, 1, 13.00, '阻值与温漂抽检', NULL, '2026-11-28 20:47:37');
INSERT INTO `srm_material` VALUES (36, 'MAT202611280036', '贴片电容', '0603 100nF 50V', '个', 29, 1, 13.00, '容量与耐压抽检', NULL, '2026-11-28 20:47:37');
INSERT INTO `srm_material` VALUES (37, 'MAT202611280037', '贴片电容', '0805 10μF 25V', '个', 29, 1, 13.00, '容量与耐压抽检', NULL, '2026-11-28 20:47:37');
INSERT INTO `srm_material` VALUES (38, 'MAT202611280038', '贴片电容', '1206 1μF 50V', '个', 29, 0, 13.00, NULL, NULL, '2026-11-28 20:47:37');
INSERT INTO `srm_material` VALUES (39, 'MAT202611280039', '铝电解电容', '100μF 35V', '个', 29, 1, 13.00, '漏电流与 ESR 抽检', NULL, '2026-11-28 20:47:37');
INSERT INTO `srm_material` VALUES (40, 'MAT202611280040', '钽电容', '10μF 16V', '个', 29, 0, 13.00, NULL, NULL, '2026-11-28 20:47:37');
INSERT INTO `srm_material` VALUES (41, 'MAT202611280041', '贴片电感', '0603 4.7μH ±10%', '个', 30, 0, 13.00, NULL, NULL, '2026-11-28 20:47:37');
INSERT INTO `srm_material` VALUES (42, 'MAT202611280042', '贴片电感', '0805 10μH ±10%', '个', 30, 0, 13.00, NULL, NULL, '2026-11-28 20:47:37');
INSERT INTO `srm_material` VALUES (43, 'MAT202611280043', '功率电感', '22μH 3A 屏蔽式', '个', 30, 1, 13.00, '电感量与饱和电流抽检', NULL, '2026-11-28 20:47:37');
INSERT INTO `srm_material` VALUES (44, 'MAT202611280044', '肖特基二极管', 'SS34 40V 3A', '个', 31, 1, 13.00, '正向压降与反向漏电抽检', NULL, '2026-11-28 20:47:37');
INSERT INTO `srm_material` VALUES (45, 'MAT202611280045', '开关二极管', '1N4148 100V 200mA', '个', 31, 0, 13.00, NULL, NULL, '2026-11-28 20:47:37');
INSERT INTO `srm_material` VALUES (46, 'MAT202611280046', '整流二极管', '1N4007 1000V 1A', '个', 31, 0, 13.00, NULL, NULL, '2026-11-28 20:47:37');
INSERT INTO `srm_material` VALUES (47, 'MAT202611280047', 'TVS二极管', 'SMAJ5.0A 双向', '个', 31, 1, 13.00, '击穿电压抽检', NULL, '2026-11-28 20:47:37');
INSERT INTO `srm_material` VALUES (48, 'MAT202611280048', 'NPN三极管', 'S8050 40V 500mA', '个', 32, 1, 13.00, 'hFE 分档抽检', NULL, '2026-11-28 20:47:37');
INSERT INTO `srm_material` VALUES (49, 'MAT202611280049', 'PNP三极管', 'S8550 25V 500mA', '个', 32, 0, 13.00, NULL, NULL, '2026-11-28 20:47:37');
INSERT INTO `srm_material` VALUES (50, 'MAT202611280050', '三极管', '2N3904 40V 200mA', '个', 32, 0, 13.00, NULL, NULL, '2026-11-28 20:47:37');
INSERT INTO `srm_material` VALUES (51, 'MAT202611280051', '接线端子', '5.08mm 2P', '个', 33, 0, 13.00, NULL, NULL, '2026-11-28 20:47:37');
INSERT INTO `srm_material` VALUES (52, 'MAT202611280052', '接线端子', '5.08mm 4P', '个', 33, 0, 13.00, NULL, NULL, '2026-11-28 20:47:37');
INSERT INTO `srm_material` VALUES (53, 'MAT202611280053', '栅栏端子', '7.62mm 6P', '个', 33, 0, 13.00, NULL, NULL, '2026-11-28 20:47:37');
INSERT INTO `srm_material` VALUES (54, 'MAT202611280054', 'FFC排线', '0.5mm 10P 80mm', '条', 34, 0, 13.00, NULL, NULL, '2026-11-28 20:47:37');
INSERT INTO `srm_material` VALUES (55, 'MAT202611280055', 'FFC排线', '0.5mm 20P 100mm', '条', 34, 0, 13.00, NULL, NULL, '2026-11-28 20:47:37');
INSERT INTO `srm_material` VALUES (56, 'MAT202611280056', 'FFC排线', '1.0mm 30P 150mm', '条', 34, 0, 13.00, NULL, NULL, '2026-11-28 20:47:37');
INSERT INTO `srm_material` VALUES (57, 'MAT202611280057', '瓦楞纸箱', '五层 400×300×250mm', '个', 35, 0, 13.00, NULL, NULL, '2026-11-28 20:47:37');
INSERT INTO `srm_material` VALUES (58, 'MAT202611280058', '瓦楞纸箱', '五层 500×400×300mm', '个', 35, 0, 13.00, NULL, NULL, '2026-11-28 20:47:37');
INSERT INTO `srm_material` VALUES (59, 'MAT202611280059', '瓦楞纸箱', '三层 300×200×150mm', '个', 35, 0, 13.00, NULL, NULL, '2026-11-28 20:47:37');
INSERT INTO `srm_material` VALUES (60, 'MAT202611280060', '内盒', '三层 200×150×80mm', '个', 36, 0, 13.00, NULL, NULL, '2026-11-28 20:47:37');
INSERT INTO `srm_material` VALUES (61, 'MAT202611280061', '内盒', '三层 250×180×100mm', '个', 36, 0, 13.00, NULL, NULL, '2026-11-28 20:47:37');
INSERT INTO `srm_material` VALUES (62, 'MAT202611280062', '彩印内盒', '三层 180×120×60mm', '个', 36, 0, 13.00, NULL, NULL, '2026-11-28 20:47:37');
INSERT INTO `srm_material` VALUES (63, 'MAT202611280063', 'EPE泡棉', '30×20×1mm', '片', 37, 0, 13.00, NULL, NULL, '2026-11-28 20:47:37');
INSERT INTO `srm_material` VALUES (64, 'MAT202611280064', 'EPE泡棉', '50×40×2mm', '片', 37, 0, 13.00, NULL, NULL, '2026-11-28 20:47:37');
INSERT INTO `srm_material` VALUES (65, 'MAT202611280065', '条码标签', '60×40mm 铜版纸', '卷', 39, 0, 13.00, NULL, NULL, '2026-11-28 20:47:37');
INSERT INTO `srm_material` VALUES (66, 'MAT202611280066', '条码标签', '80×50mm 热敏纸', '卷', 39, 0, 13.00, NULL, NULL, '2026-11-28 20:47:37');
INSERT INTO `srm_material` VALUES (67, 'MAT202611280067', '警示标签', '100×80mm 不干胶', '张', 40, 0, 13.00, NULL, NULL, '2026-11-28 20:47:37');
INSERT INTO `srm_material` VALUES (68, 'MAT202611280068', '警示标签', '120×100mm 不干胶', '张', 40, 0, 13.00, NULL, NULL, '2026-11-28 20:47:37');
INSERT INTO `srm_material` VALUES (69, 'MAT202611280069', '合格证标签', '50×30mm 铜版纸', '张', 41, 0, 13.00, NULL, NULL, '2026-11-28 20:47:37');
INSERT INTO `srm_material` VALUES (70, 'MAT202611280070', '合格证标签', '60×40mm 铜版纸', '张', 41, 0, 13.00, NULL, NULL, '2026-11-28 20:47:37');
INSERT INTO `srm_material` VALUES (71, 'MAT202611280071', '结构胶', '双组份环氧 1kg/桶', '桶', 42, 0, 13.00, NULL, NULL, '2026-11-28 20:47:37');
INSERT INTO `srm_material` VALUES (72, 'MAT202611280072', '结构胶', '丙烯酸 AB胶 500g/套', '套', 42, 0, 13.00, NULL, NULL, '2026-11-28 20:47:37');
INSERT INTO `srm_material` VALUES (73, 'MAT202611280073', '密封胶', '硅酮中性 300ml/支', '支', 43, 0, 13.00, NULL, NULL, '2026-11-28 20:47:37');
INSERT INTO `srm_material` VALUES (74, 'MAT202611280074', '密封胶', '聚氨酯 600ml/支', '支', 43, 0, 13.00, NULL, NULL, '2026-11-28 20:47:37');
INSERT INTO `srm_material` VALUES (75, 'MAT202611280075', '防锈油', '溶剂型 20L/桶', '桶', 44, 0, 13.00, NULL, NULL, '2026-11-28 20:47:37');
INSERT INTO `srm_material` VALUES (76, 'MAT202611280076', '工业清洗剂', '中性 25kg/桶', '桶', 45, 0, 13.00, NULL, NULL, '2026-11-28 20:47:37');
INSERT INTO `srm_material` VALUES (77, 'MAT202611280077', 'A4 复印纸', '70g 500张/包', '包', 46, 0, 13.00, NULL, NULL, '2026-11-28 20:47:37');
INSERT INTO `srm_material` VALUES (78, 'MAT202611280078', 'A4 彩色复印纸', '80g 100张/包', '包', 46, 0, 13.00, NULL, NULL, '2026-11-28 20:47:37');
INSERT INTO `srm_material` VALUES (79, 'MAT202611280079', '打印纸', '241×279mm 三联', '盒', 47, 0, 13.00, NULL, NULL, '2026-11-28 20:47:37');
INSERT INTO `srm_material` VALUES (80, 'MAT202611280080', '打印纸', '381×279mm 四联', '盒', 47, 0, 13.00, NULL, NULL, '2026-11-28 20:47:37');

-- ----------------------------
-- Table structure for srm_material_category
-- ----------------------------
DROP TABLE IF EXISTS `srm_material_category`;
CREATE TABLE `srm_material_category`  (
  `material_category_id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `parent_id` bigint NOT NULL DEFAULT 0 COMMENT '上级分类，0 表示根',
  `category_name` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '分类名称',
  `category_level` tinyint NOT NULL DEFAULT 1 COMMENT '层级：1/2/3',
  `sort` int NOT NULL DEFAULT 0 COMMENT '排序，同级升序',
  `status` varchar(16) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL DEFAULT 'ENABLE' COMMENT '状态：ENABLE 启用 / DISABLE 停用',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`material_category_id`) USING BTREE,
  INDEX `idx_parent`(`parent_id` ASC) USING BTREE,
  INDEX `idx_status`(`status` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 50 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_bin COMMENT = '物料分类表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Records of srm_material_category
-- ----------------------------
INSERT INTO `srm_material_category` VALUES (1, 0, '金属件', 1, 1, 'ENABLE', '2026-11-28 17:08:19', '2026-11-28 17:08:19');
INSERT INTO `srm_material_category` VALUES (2, 0, '电子元器件', 1, 2, 'ENABLE', '2026-11-28 17:08:19', '2026-11-28 17:08:19');
INSERT INTO `srm_material_category` VALUES (3, 0, '包装材料', 1, 3, 'ENABLE', '2026-11-28 17:08:19', '2026-11-28 17:08:19');
INSERT INTO `srm_material_category` VALUES (4, 0, '化工原料', 1, 4, 'ENABLE', '2026-11-28 17:08:19', '2026-11-28 17:08:19');
INSERT INTO `srm_material_category` VALUES (5, 0, '办公耗材', 1, 5, 'ENABLE', '2026-11-28 17:08:19', '2026-11-28 17:08:19');
INSERT INTO `srm_material_category` VALUES (6, 1, '五金标准件', 2, 1, 'ENABLE', '2026-11-28 17:08:19', '2026-11-28 17:33:13');
INSERT INTO `srm_material_category` VALUES (7, 1, '钣金件', 2, 2, 'ENABLE', '2026-11-28 17:08:19', '2026-11-28 17:33:13');
INSERT INTO `srm_material_category` VALUES (8, 1, '铸件', 2, 3, 'ENABLE', '2026-11-28 17:08:19', '2026-11-28 17:33:13');
INSERT INTO `srm_material_category` VALUES (9, 1, '弹簧件', 2, 4, 'ENABLE', '2026-11-28 17:08:19', '2026-11-28 17:33:13');
INSERT INTO `srm_material_category` VALUES (10, 2, '被动器件', 2, 1, 'ENABLE', '2026-11-28 17:08:19', '2026-11-28 17:08:19');
INSERT INTO `srm_material_category` VALUES (11, 2, '主动器件', 2, 2, 'ENABLE', '2026-11-28 17:08:19', '2026-11-28 17:08:19');
INSERT INTO `srm_material_category` VALUES (12, 2, '连接器', 2, 3, 'ENABLE', '2026-11-28 17:08:19', '2026-11-28 17:08:19');
INSERT INTO `srm_material_category` VALUES (13, 3, '纸箱', 2, 1, 'ENABLE', '2026-11-28 17:08:19', '2026-11-28 17:08:19');
INSERT INTO `srm_material_category` VALUES (14, 3, '缓冲材料', 2, 2, 'ENABLE', '2026-11-28 17:08:19', '2026-11-28 17:08:19');
INSERT INTO `srm_material_category` VALUES (15, 3, '标签', 2, 3, 'ENABLE', '2026-11-28 17:08:19', '2026-11-28 17:08:19');
INSERT INTO `srm_material_category` VALUES (16, 4, '胶粘剂', 2, 1, 'ENABLE', '2026-11-28 17:08:19', '2026-11-28 17:32:06');
INSERT INTO `srm_material_category` VALUES (17, 4, '表面处理剂', 2, 2, 'ENABLE', '2026-11-28 17:08:19', '2026-11-28 17:32:06');
INSERT INTO `srm_material_category` VALUES (18, 5, '办公用纸', 2, 1, 'ENABLE', '2026-11-28 17:08:19', '2026-11-28 17:08:19');
INSERT INTO `srm_material_category` VALUES (19, 5, '文具', 2, 2, 'DISABLE', '2026-11-28 17:08:19', '2026-11-28 17:21:34');
INSERT INTO `srm_material_category` VALUES (20, 6, '螺丝', 3, 1, 'ENABLE', '2026-11-28 17:08:19', '2026-11-28 17:33:30');
INSERT INTO `srm_material_category` VALUES (21, 6, '螺母', 3, 2, 'ENABLE', '2026-11-28 17:08:19', '2026-11-28 17:33:30');
INSERT INTO `srm_material_category` VALUES (22, 6, '垫片', 3, 3, 'ENABLE', '2026-11-28 17:08:19', '2026-11-28 17:33:13');
INSERT INTO `srm_material_category` VALUES (23, 7, '机箱外壳', 3, 1, 'ENABLE', '2026-11-28 17:08:19', '2026-11-28 17:08:19');
INSERT INTO `srm_material_category` VALUES (24, 7, '支架', 3, 2, 'ENABLE', '2026-11-28 17:08:19', '2026-11-28 17:08:19');
INSERT INTO `srm_material_category` VALUES (25, 8, '铝铸件', 3, 1, 'ENABLE', '2026-11-28 17:08:19', '2026-11-28 17:08:19');
INSERT INTO `srm_material_category` VALUES (26, 9, '压缩弹簧', 3, 1, 'ENABLE', '2026-11-28 17:08:19', '2026-11-28 17:08:19');
INSERT INTO `srm_material_category` VALUES (27, 9, '拉伸弹簧', 3, 2, 'ENABLE', '2026-11-28 17:08:19', '2026-11-28 17:08:19');
INSERT INTO `srm_material_category` VALUES (28, 10, '电阻', 3, 1, 'ENABLE', '2026-11-28 17:08:19', '2026-11-28 17:08:19');
INSERT INTO `srm_material_category` VALUES (29, 10, '电容', 3, 2, 'ENABLE', '2026-11-28 17:08:19', '2026-11-28 17:08:19');
INSERT INTO `srm_material_category` VALUES (30, 10, '电感', 3, 3, 'ENABLE', '2026-11-28 17:08:19', '2026-11-28 17:08:19');
INSERT INTO `srm_material_category` VALUES (31, 11, '二极管', 3, 1, 'ENABLE', '2026-11-28 17:08:19', '2026-11-28 17:08:19');
INSERT INTO `srm_material_category` VALUES (32, 11, '三极管', 3, 2, 'ENABLE', '2026-11-28 17:08:19', '2026-11-28 17:08:19');
INSERT INTO `srm_material_category` VALUES (33, 12, '端子', 3, 1, 'ENABLE', '2026-11-28 17:08:19', '2026-11-28 17:08:19');
INSERT INTO `srm_material_category` VALUES (34, 12, '排线', 3, 2, 'ENABLE', '2026-11-28 17:08:19', '2026-11-28 17:08:19');
INSERT INTO `srm_material_category` VALUES (35, 13, '外箱', 3, 1, 'ENABLE', '2026-11-28 17:08:19', '2026-11-28 17:08:19');
INSERT INTO `srm_material_category` VALUES (36, 13, '内盒', 3, 2, 'ENABLE', '2026-11-28 17:08:19', '2026-11-28 17:08:19');
INSERT INTO `srm_material_category` VALUES (37, 14, '泡棉', 3, 1, 'ENABLE', '2026-11-28 17:08:19', '2026-11-28 17:08:19');
INSERT INTO `srm_material_category` VALUES (38, 14, '气泡膜', 3, 2, 'DISABLE', '2026-11-28 17:08:19', '2026-11-28 17:08:19');
INSERT INTO `srm_material_category` VALUES (39, 15, '条码标签', 3, 1, 'ENABLE', '2026-11-28 17:08:19', '2026-11-28 17:32:06');
INSERT INTO `srm_material_category` VALUES (40, 15, '警示标签', 3, 2, 'ENABLE', '2026-11-28 17:08:19', '2026-11-28 17:32:06');
INSERT INTO `srm_material_category` VALUES (41, 15, '合格证标签', 3, 3, 'ENABLE', '2026-11-28 17:08:19', '2026-11-28 17:32:06');
INSERT INTO `srm_material_category` VALUES (42, 16, '结构胶', 3, 1, 'ENABLE', '2026-11-28 17:08:19', '2026-11-28 17:08:19');
INSERT INTO `srm_material_category` VALUES (43, 16, '密封胶', 3, 2, 'ENABLE', '2026-11-28 17:08:19', '2026-11-28 17:08:19');
INSERT INTO `srm_material_category` VALUES (44, 17, '防锈油', 3, 1, 'ENABLE', '2026-11-28 17:08:19', '2026-11-28 17:08:19');
INSERT INTO `srm_material_category` VALUES (45, 17, '清洗剂', 3, 2, 'ENABLE', '2026-11-28 17:08:19', '2026-11-28 17:08:19');
INSERT INTO `srm_material_category` VALUES (46, 18, 'A4 纸', 3, 1, 'ENABLE', '2026-11-28 17:08:19', '2026-11-28 17:08:19');
INSERT INTO `srm_material_category` VALUES (47, 18, '打印纸', 3, 2, 'ENABLE', '2026-11-28 17:08:19', '2026-11-28 17:08:19');
INSERT INTO `srm_material_category` VALUES (48, 19, '中性笔', 3, 1, 'DISABLE', '2026-11-28 17:08:19', '2026-11-28 17:08:19');
INSERT INTO `srm_material_category` VALUES (49, 19, '文件夹', 3, 2, 'DISABLE', '2026-11-28 17:08:19', '2026-11-28 17:08:19');

-- ----------------------------
-- Table structure for srm_price_list
-- ----------------------------
DROP TABLE IF EXISTS `srm_price_list`;
CREATE TABLE `srm_price_list`  (
  `price_id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `supplier_id` bigint NOT NULL COMMENT '供应商ID',
  `material_id` bigint NOT NULL COMMENT '物料ID',
  `price` decimal(18, 4) NOT NULL COMMENT '含税单价',
  `tax_rate` decimal(6, 2) NOT NULL DEFAULT 13.00 COMMENT '税率（百分比），默认带出物料默认税率',
  `start_date` date NOT NULL COMMENT '生效日期',
  `end_date` date NOT NULL COMMENT '失效日期',
  `remark` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '备注',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`price_id`) USING BTREE,
  INDEX `idx_supplier`(`supplier_id` ASC) USING BTREE,
  INDEX `idx_material`(`material_id` ASC) USING BTREE,
  INDEX `idx_end_date`(`end_date` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 16 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_bin COMMENT = '采购价目表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Records of srm_price_list
-- ----------------------------
INSERT INTO `srm_price_list` VALUES (1, 1, 1, 0.3500, 13.00, '2026-05-13', '2026-11-19', '示例价目-六角螺栓', '2026-11-29 15:03:24');
INSERT INTO `srm_price_list` VALUES (2, 1, 17, 86.0000, 13.00, '2026-06-22', '2026-12-19', '示例价目-1U机箱外壳', '2026-11-29 15:03:24');
INSERT INTO `srm_price_list` VALUES (3, 1, 31, 0.0120, 13.00, '2026-09-30', '2027-11-29', '示例价目-贴片电阻', '2026-11-29 15:03:24');
INSERT INTO `srm_price_list` VALUES (4, 1, 57, 0.8500, 13.00, '2026-12-02', '2026-12-29', '示例价目-瓦楞纸箱', '2026-11-29 15:03:24');
INSERT INTO `srm_price_list` VALUES (5, 2, 1, 0.3500, 13.00, '2026-05-13', '2026-11-19', '示例价目-六角螺栓', '2026-11-29 15:03:24');
INSERT INTO `srm_price_list` VALUES (6, 2, 17, 86.0000, 13.00, '2026-06-22', '2026-12-19', '示例价目-1U机箱外壳', '2026-11-29 15:03:24');
INSERT INTO `srm_price_list` VALUES (7, 2, 31, 0.0120, 13.00, '2026-09-30', '2027-11-29', '示例价目-贴片电阻', '2026-11-29 15:03:24');
INSERT INTO `srm_price_list` VALUES (8, 2, 57, 0.8500, 13.00, '2026-12-02', '2026-12-29', '示例价目-瓦楞纸箱', '2026-11-29 15:03:24');
INSERT INTO `srm_price_list` VALUES (9, 3, 1, 0.3500, 13.00, '2026-05-13', '2026-11-19', '示例价目-六角螺栓', '2026-11-29 15:03:24');
INSERT INTO `srm_price_list` VALUES (10, 3, 17, 86.0000, 13.00, '2026-06-22', '2026-12-19', '示例价目-1U机箱外壳', '2026-11-29 15:03:24');
INSERT INTO `srm_price_list` VALUES (11, 3, 31, 0.0120, 13.00, '2026-09-30', '2027-11-29', '示例价目-贴片电阻', '2026-11-29 15:03:24');
INSERT INTO `srm_price_list` VALUES (12, 3, 57, 0.8500, 13.00, '2026-11-02', '2026-12-29', '示例价目-瓦楞纸箱', '2026-11-29 15:03:24');

-- ----------------------------
-- Table structure for srm_purchase_order
-- ----------------------------
DROP TABLE IF EXISTS `srm_purchase_order`;
CREATE TABLE `srm_purchase_order`  (
  `purchase_order_id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `order_no` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '订单号：PO+yyyyMMdd+4位流水',
  `supplier_id` bigint NOT NULL COMMENT '供应商ID，关联 srm_supplier.supplier_id',
  `supplier_code` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '供应商编码（快照）',
  `supplier_name` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '供应商名称（快照）',
  `buyer_id` bigint NOT NULL COMMENT '负责采购员，关联 user.user_id',
  `contract_id` bigint NULL DEFAULT NULL COMMENT '关联合同ID，关联 srm_contract.contract_id',
  `contract_no` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '合同单号（快照）',
  `source_inquiry_id` bigint NULL DEFAULT NULL COMMENT '来源询价单ID，关联 srm_inquiry.inquiry_id',
  `source_inquiry_no` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '来源询价单号（快照）',
  `delivery_address` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '交货地址',
  `payment_terms` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '付款条件',
  `amount` decimal(18, 2) NOT NULL DEFAULT 0.00 COMMENT '订单含税总金额',
  `status` varchar(16) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL DEFAULT 'DRAFT' COMMENT '状态：DRAFT/PENDING_AUDIT/APPROVED/PARTIAL/COMPLETED/CLOSED/CANCELLED',
  `audit_status` tinyint NOT NULL DEFAULT 0 COMMENT '审批状态：0待审批 1通过 2驳回',
  `audit_by` bigint NULL DEFAULT NULL COMMENT '审批人，关联 user.user_id',
  `audit_time` datetime NULL DEFAULT NULL COMMENT '审批时间',
  `audit_remark` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '审批意见',
  `close_reason` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '关闭原因',
  `remark` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '备注',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`purchase_order_id`) USING BTREE,
  UNIQUE INDEX `uk_order_no`(`order_no` ASC) USING BTREE,
  INDEX `idx_supplier`(`supplier_id` ASC) USING BTREE,
  INDEX `idx_buyer`(`buyer_id` ASC) USING BTREE,
  INDEX `idx_status`(`status` ASC) USING BTREE,
  INDEX `idx_source_inquiry`(`source_inquiry_id` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 4 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_bin COMMENT = '采购订单' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Records of srm_purchase_order
-- ----------------------------
INSERT INTO `srm_purchase_order` VALUES (2, 'PO202611300001', 2, 'SUP7b1d4f60', '苏州华辰电子材料有限公司', 1, NULL, NULL, 10, 'RFQ202611300001', '一号仓库', '月结30天', 13300.00, 'COMPLETED', 1, 1, '2026-11-30 16:57:14', NULL, NULL, '', '2026-11-30 16:56:58');
INSERT INTO `srm_purchase_order` VALUES (3, 'PO202612020001', 8, 'SUP6b8d1c47', '惠州市鑫源线材有限公司', 1, NULL, NULL, 12, 'RFQ202612010002', '一号仓库', '即时转账', 30.00, 'COMPLETED', 1, 1, '2026-12-02 10:16:20', NULL, NULL, '', '2026-12-02 10:16:09');

-- ----------------------------
-- Table structure for srm_purchase_order_item
-- ----------------------------
DROP TABLE IF EXISTS `srm_purchase_order_item`;
CREATE TABLE `srm_purchase_order_item`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `order_id` bigint NOT NULL COMMENT '订单ID，关联 srm_purchase_order.purchase_order_id',
  `material_id` bigint NOT NULL COMMENT '物料ID，关联 srm_material.material_id',
  `material_code` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '物料编码（快照）',
  `material_name` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '物料名称（快照）',
  `spec` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '规格型号（快照）',
  `unit` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '单位（快照）',
  `quantity` decimal(18, 4) NOT NULL COMMENT '数量',
  `price` decimal(18, 4) NOT NULL COMMENT '含税单价',
  `tax_rate` decimal(6, 2) NOT NULL DEFAULT 0.00 COMMENT '税率（%）',
  `amount` decimal(18, 2) NOT NULL DEFAULT 0.00 COMMENT '行含税金额',
  `delivery_date` date NOT NULL COMMENT '需求交期',
  `received_quantity` decimal(18, 4) NOT NULL DEFAULT 0.0000 COMMENT '累计收货数量',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_order`(`order_id` ASC) USING BTREE,
  INDEX `idx_material`(`material_id` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 6 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_bin COMMENT = '采购订单明细' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Records of srm_purchase_order_item
-- ----------------------------
INSERT INTO `srm_purchase_order_item` VALUES (3, 2, 70, 'MAT202611280070', '合格证标签', '60×40mm 铜版纸', '张', 1000.0000, 0.3000, 13.00, 300.00, '2026-12-06', 1000.0000, '2026-11-30 16:56:58');
INSERT INTO `srm_purchase_order_item` VALUES (4, 2, 76, 'MAT202611280076', '工业清洗剂', '中性 25kg/桶', '桶', 100.0000, 130.0000, 13.00, 13000.00, '2026-12-06', 100.0000, '2026-11-30 16:56:58');
INSERT INTO `srm_purchase_order_item` VALUES (5, 3, 70, 'MAT202611280070', '合格证标签', '60×40mm 铜版纸', '张', 100.0000, 0.3000, 13.00, 30.00, '2026-12-20', 100.0000, '2026-12-02 10:16:09');

-- ----------------------------
-- Table structure for srm_purchase_requirement
-- ----------------------------
DROP TABLE IF EXISTS `srm_purchase_requirement`;
CREATE TABLE `srm_purchase_requirement`  (
  `requirement_id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `requirement_no` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '申请单号，PR+yyyyMMdd+4位流水',
  `apply_dept` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '申请部门',
  `buyer_id` bigint NOT NULL COMMENT '采购员，关联 user.user_id',
  `total_amount` decimal(18, 2) NOT NULL DEFAULT 0.00 COMMENT '预估总金额（行金额汇总）',
  `status` varchar(16) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL DEFAULT 'DRAFT' COMMENT '状态：DRAFT/PENDING/APPROVED/CONVERTED',
  `audit_status` tinyint NOT NULL DEFAULT 0 COMMENT '审批状态：0待审批 1通过 2驳回',
  `audit_by` bigint NULL DEFAULT NULL COMMENT '审批人，关联 user.user_id',
  `audit_time` datetime NULL DEFAULT NULL COMMENT '审批时间',
  `audit_remark` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '审批意见',
  `remark` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '备注',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`requirement_id`) USING BTREE,
  UNIQUE INDEX `uk_requirement_no`(`requirement_no` ASC) USING BTREE,
  INDEX `idx_status`(`status` ASC) USING BTREE,
  INDEX `idx_buyer`(`buyer_id` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 6 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_bin COMMENT = '采购申请' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Records of srm_purchase_requirement
-- ----------------------------
INSERT INTO `srm_purchase_requirement` VALUES (4, 'PR202611300001', '生产部', 1, 16000.00, 'CONVERTED', 1, 1, '2026-11-30 16:54:20', NULL, '生产线使用', '2026-11-30 16:54:11');
INSERT INTO `srm_purchase_requirement` VALUES (5, 'PR202612010001', '生产部', 1, 1600.00, 'CONVERTED', 1, 1, '2026-12-01 16:36:10', '同意采购', '步骤24 图自检数据', '2026-12-01 16:36:10');

-- ----------------------------
-- Table structure for srm_purchase_requirement_item
-- ----------------------------
DROP TABLE IF EXISTS `srm_purchase_requirement_item`;
CREATE TABLE `srm_purchase_requirement_item`  (
  `item_id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `requirement_id` bigint NOT NULL COMMENT '采购申请ID',
  `material_id` bigint NOT NULL COMMENT '物料ID，关联 srm_material.material_id',
  `material_code` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '物料编码（快照）',
  `material_name` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '物料名称（快照）',
  `spec` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '规格型号（快照）',
  `unit` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '单位（快照）',
  `quantity` decimal(18, 4) NOT NULL COMMENT '申请数量',
  `converted_quantity` decimal(18, 4) NOT NULL DEFAULT 0.0000 COMMENT '已转询价/下单数量',
  `demand_date` date NOT NULL COMMENT '需求日期',
  `est_price` decimal(18, 4) NOT NULL COMMENT '预估含税单价',
  `amount` decimal(18, 2) NOT NULL COMMENT '行金额（数量×预估单价，四舍五入2位）',
  `remark` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '备注',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`item_id`) USING BTREE,
  INDEX `idx_requirement`(`requirement_id` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 10 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_bin COMMENT = '采购申请明细' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Records of srm_purchase_requirement_item
-- ----------------------------
INSERT INTO `srm_purchase_requirement_item` VALUES (7, 4, 70, 'MAT202611280070', '合格证标签', '60×40mm 铜版纸', '张', 1000.0000, 0.0000, '2026-12-06', 1.0000, 1000.00, '', '2026-11-30 16:54:11');
INSERT INTO `srm_purchase_requirement_item` VALUES (8, 4, 76, 'MAT202611280076', '工业清洗剂', '中性 25kg/桶', '桶', 100.0000, 0.0000, '2026-12-06', 150.0000, 15000.00, '', '2026-11-30 16:54:11');
INSERT INTO `srm_purchase_requirement_item` VALUES (9, 5, 70, 'MAT202611280070', '合格证标签', '60×40mm 铜版纸', '张', 100.0000, 0.0000, '2026-12-20', 16.0000, 1600.00, '步骤24 图自检数据', '2026-12-01 16:36:10');

-- ----------------------------
-- Table structure for srm_quotation
-- ----------------------------
DROP TABLE IF EXISTS `srm_quotation`;
CREATE TABLE `srm_quotation`  (
  `quotation_id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `quotation_no` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '报价单号，QT+yyyyMMdd+4位流水',
  `inquiry_id` bigint NOT NULL COMMENT '询价单ID，关联 srm_inquiry.inquiry_id',
  `supplier_id` bigint NOT NULL COMMENT '供应商ID，关联 srm_supplier.supplier_id',
  `supplier_code` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '供应商编码（快照）',
  `supplier_name` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '供应商名称（快照）',
  `quote_source` varchar(16) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '报价来源：PHONE电话/EMAIL邮件/ONSITE现场',
  `payment_terms` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '付款条件',
  `valid_until` date NULL DEFAULT NULL COMMENT '报价有效期',
  `total_amount` decimal(18, 2) NOT NULL DEFAULT 0.00 COMMENT '报价总额（含税，后端计算）',
  `remark` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '备注',
  `create_by` bigint NOT NULL COMMENT '代录人，关联 user.user_id',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`quotation_id`) USING BTREE,
  UNIQUE INDEX `uk_quotation_no`(`quotation_no` ASC) USING BTREE,
  UNIQUE INDEX `uk_inquiry_supplier`(`inquiry_id` ASC, `supplier_id` ASC) USING BTREE,
  INDEX `idx_supplier`(`supplier_id` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 9 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_bin COMMENT = '供应商报价单' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Records of srm_quotation
-- ----------------------------
INSERT INTO `srm_quotation` VALUES (1, 'QT202611290001', 5, 8, 'SUP6b8d1c47', '惠州市鑫源线材有限公司', 'PHONE', '12', NULL, 144.00, '', 1, '2026-11-29 21:49:34');
INSERT INTO `srm_quotation` VALUES (2, 'QT202611290002', 5, 3, 'SUP9a2e5c31', '深圳市恒达包装制品有限公司', 'PHONE', '12', NULL, 1344.00, '', 1, '2026-11-29 21:49:51');
INSERT INTO `srm_quotation` VALUES (3, 'QT202611300001', 9, 8, 'SUP6b8d1c47', '惠州市鑫源线材有限公司', 'PHONE', '月结', '2026-12-08', 28400.00, '', 1, '2026-11-30 12:01:18');
INSERT INTO `srm_quotation` VALUES (4, 'QT202611300002', 9, 2, 'SUP7b1d4f60', '苏州华辰电子材料有限公司', 'PHONE', '月结', '2027-01-10', 29200.00, '', 1, '2026-11-30 12:01:43');
INSERT INTO `srm_quotation` VALUES (5, 'QT202611300003', 10, 5, 'SUP5e7f2a93', '宁波市海天机械配件有限公司', 'PHONE', '月结30天', '2026-12-03', 12600.00, '', 1, '2026-11-30 16:55:15');
INSERT INTO `srm_quotation` VALUES (6, 'QT202611300004', 10, 2, 'SUP7b1d4f60', '苏州华辰电子材料有限公司', 'PHONE', '月结30天', NULL, 13300.00, '', 1, '2026-11-30 16:55:35');
INSERT INTO `srm_quotation` VALUES (7, 'QT202612020001', 12, 8, 'SUP6b8d1c47', '惠州市鑫源线材有限公司', 'PHONE', '月结30天', '2026-12-31', 30.00, '', 1, '2026-12-02 10:14:18');
INSERT INTO `srm_quotation` VALUES (8, 'QT202612020002', 12, 2, 'SUP7b1d4f60', '苏州华辰电子材料有限公司', 'PHONE', '月结30天', '2027-01-08', 20.00, '', 1, '2026-12-02 10:14:37');

-- ----------------------------
-- Table structure for srm_quotation_item
-- ----------------------------
DROP TABLE IF EXISTS `srm_quotation_item`;
CREATE TABLE `srm_quotation_item`  (
  `quotation_item_id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `quotation_id` bigint NOT NULL COMMENT '报价单ID，关联 srm_quotation.quotation_id',
  `inquiry_item_id` bigint NOT NULL COMMENT '询价明细ID，关联 srm_inquiry_item.item_id',
  `material_id` bigint NOT NULL COMMENT '物料ID，关联 srm_material.material_id',
  `material_code` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '物料编码（快照）',
  `material_name` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '物料名称（快照）',
  `spec` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '规格型号（快照）',
  `unit` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '单位（快照）',
  `price` decimal(18, 4) NOT NULL COMMENT '含税单价',
  `tax_rate` decimal(6, 2) NOT NULL DEFAULT 0.00 COMMENT '税率（%）',
  `delivery_days` int NOT NULL COMMENT '承诺交期（天）',
  `amount` decimal(18, 2) NOT NULL DEFAULT 0.00 COMMENT '行含税金额（后端计算）',
  `remark` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '备注',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`quotation_item_id`) USING BTREE,
  UNIQUE INDEX `uk_quotation_item`(`quotation_id` ASC, `inquiry_item_id` ASC) USING BTREE,
  INDEX `idx_quotation`(`quotation_id` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 15 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_bin COMMENT = '供应商报价明细' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Records of srm_quotation_item
-- ----------------------------
INSERT INTO `srm_quotation_item` VALUES (1, 1, 6, 80, 'MAT202611280080', '打印纸', '381×279mm 四联', '盒', 12.0000, 13.00, 12, 144.00, '12', '2026-11-29 21:49:34');
INSERT INTO `srm_quotation_item` VALUES (2, 2, 6, 80, 'MAT202611280080', '打印纸', '381×279mm 四联', '盒', 112.0000, 13.00, 12, 1344.00, '', '2026-11-29 21:49:51');
INSERT INTO `srm_quotation_item` VALUES (5, 4, 11, 76, 'MAT202611280076', '工业清洗剂', '中性 25kg/桶', '桶', 290.0000, 13.00, 12, 29000.00, '', '2026-11-30 12:01:43');
INSERT INTO `srm_quotation_item` VALUES (6, 4, 12, 74, 'MAT202611280074', '密封胶', '聚氨酯 600ml/支', '支', 10.0000, 13.00, 12, 200.00, '', '2026-11-30 12:01:43');
INSERT INTO `srm_quotation_item` VALUES (7, 3, 11, 76, 'MAT202611280076', '工业清洗剂', '中性 25kg/桶', '桶', 280.0000, 13.00, 10, 28000.00, '', '2026-11-30 12:01:50');
INSERT INTO `srm_quotation_item` VALUES (8, 3, 12, 74, 'MAT202611280074', '密封胶', '聚氨酯 600ml/支', '支', 20.0000, 13.00, 10, 400.00, '', '2026-11-30 12:01:50');
INSERT INTO `srm_quotation_item` VALUES (9, 5, 13, 70, 'MAT202611280070', '合格证标签', '60×40mm 铜版纸', '张', 0.6000, 13.00, 15, 600.00, '', '2026-11-30 16:55:15');
INSERT INTO `srm_quotation_item` VALUES (10, 5, 14, 76, 'MAT202611280076', '工业清洗剂', '中性 25kg/桶', '桶', 120.0000, 13.00, 15, 12000.00, '', '2026-11-30 16:55:15');
INSERT INTO `srm_quotation_item` VALUES (11, 6, 13, 70, 'MAT202611280070', '合格证标签', '60×40mm 铜版纸', '张', 0.3000, 13.00, 9, 300.00, '', '2026-11-30 16:55:35');
INSERT INTO `srm_quotation_item` VALUES (12, 6, 14, 76, 'MAT202611280076', '工业清洗剂', '中性 25kg/桶', '桶', 130.0000, 13.00, 9, 13000.00, '', '2026-11-30 16:55:35');
INSERT INTO `srm_quotation_item` VALUES (13, 7, 17, 70, 'MAT202611280070', '合格证标签', '60×40mm 铜版纸', '张', 0.3000, 13.00, 3, 30.00, '', '2026-12-02 10:14:18');
INSERT INTO `srm_quotation_item` VALUES (14, 8, 17, 70, 'MAT202611280070', '合格证标签', '60×40mm 铜版纸', '张', 0.2000, 13.00, 20, 20.00, '', '2026-12-02 10:14:37');

-- ----------------------------
-- Table structure for srm_receipt
-- ----------------------------
DROP TABLE IF EXISTS `srm_receipt`;
CREATE TABLE `srm_receipt`  (
  `receipt_id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `receipt_no` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '收货单号：GR+yyyyMMdd+4位流水',
  `order_id` bigint NOT NULL COMMENT '采购订单ID，关联 srm_purchase_order.purchase_order_id',
  `order_no` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '订单号（快照）',
  `supplier_id` bigint NOT NULL COMMENT '供应商ID，关联 srm_supplier.supplier_id',
  `supplier_code` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '供应商编码（快照）',
  `supplier_name` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '供应商名称（快照）',
  `buyer_id` bigint NOT NULL COMMENT '负责采购员，关联 user.user_id',
  `delivery_no` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '送货单号',
  `receive_date` date NOT NULL COMMENT '到货日期',
  `remark` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '备注',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`receipt_id`) USING BTREE,
  UNIQUE INDEX `uk_receipt_no`(`receipt_no` ASC) USING BTREE,
  INDEX `idx_order`(`order_id` ASC) USING BTREE,
  INDEX `idx_supplier`(`supplier_id` ASC) USING BTREE,
  INDEX `idx_buyer`(`buyer_id` ASC) USING BTREE,
  INDEX `idx_receive_date`(`receive_date` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 4 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_bin COMMENT = '收货单' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Records of srm_receipt
-- ----------------------------
INSERT INTO `srm_receipt` VALUES (2, 'GR202611300001', 2, 'PO202611300001', 2, 'SUP7b1d4f60', '苏州华辰电子材料有限公司', 1, '015151548', '2026-11-30', NULL, '2026-11-30 16:57:39');
INSERT INTO `srm_receipt` VALUES (3, 'GR202612020001', 3, 'PO202612020001', 8, 'SUP6b8d1c47', '惠州市鑫源线材有限公司', 1, '0269898141', '2026-12-02', '已到货', '2026-12-02 10:16:43');

-- ----------------------------
-- Table structure for srm_receipt_item
-- ----------------------------
DROP TABLE IF EXISTS `srm_receipt_item`;
CREATE TABLE `srm_receipt_item`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `receipt_id` bigint NOT NULL COMMENT '收货单ID，关联 srm_receipt.receipt_id',
  `order_item_id` bigint NOT NULL COMMENT '订单明细ID，关联 srm_purchase_order_item.id',
  `material_id` bigint NOT NULL COMMENT '物料ID，关联 srm_material.material_id',
  `material_code` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '物料编码（快照）',
  `material_name` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '物料名称（快照）',
  `spec` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '规格型号（快照）',
  `unit` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '单位（快照）',
  `price` decimal(18, 4) NOT NULL COMMENT '含税单价（订单快照）',
  `tax_rate` decimal(6, 2) NOT NULL DEFAULT 0.00 COMMENT '税率（%）',
  `quantity` decimal(18, 4) NOT NULL COMMENT '本次实收数量',
  `amount` decimal(18, 2) NOT NULL DEFAULT 0.00 COMMENT '行含税金额（数量×单价，保留2位）',
  `batch_no` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '批次号',
  `returned_quantity` decimal(18, 4) NOT NULL DEFAULT 0.0000 COMMENT '累计已退数量',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_receipt`(`receipt_id` ASC) USING BTREE,
  INDEX `idx_order_item`(`order_item_id` ASC) USING BTREE,
  INDEX `idx_material`(`material_id` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 6 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_bin COMMENT = '收货明细' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Records of srm_receipt_item
-- ----------------------------
INSERT INTO `srm_receipt_item` VALUES (3, 2, 3, 70, 'MAT202611280070', '合格证标签', '60×40mm 铜版纸', '张', 0.3000, 13.00, 1000.0000, 300.00, '003', 0.0000, '2026-11-30 16:57:39');
INSERT INTO `srm_receipt_item` VALUES (4, 2, 4, 76, 'MAT202611280076', '工业清洗剂', '中性 25kg/桶', '桶', 130.0000, 13.00, 100.0000, 13000.00, '004', 0.0000, '2026-11-30 16:57:39');
INSERT INTO `srm_receipt_item` VALUES (5, 3, 5, 70, 'MAT202611280070', '合格证标签', '60×40mm 铜版纸', '张', 0.3000, 13.00, 100.0000, 30.00, '06963', 0.0000, '2026-12-02 10:16:43');

-- ----------------------------
-- Table structure for srm_supplier
-- ----------------------------
DROP TABLE IF EXISTS `srm_supplier`;
CREATE TABLE `srm_supplier`  (
  `supplier_id` bigint NOT NULL AUTO_INCREMENT,
  `supplier_code` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '供应商编码，规则 SUP+yyyyMMdd+短UUID',
  `supplier_name` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '供应商全称',
  `supplier_level` varchar(16) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT 'GENERAL' COMMENT '分级：STRATEGIC/CORE/GENERAL/BACKUP',
  `supplier_status` varchar(16) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL DEFAULT 'QUALIFIED' COMMENT '状态：QUALIFIED/SUSPENDED/ELIMINATED/BLACKLIST',
  `address` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '详细地址',
  `contact_name` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '主联系人',
  `contact_phone` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '联系电话',
  `bank_name` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '开户行',
  `bank_account` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '银行账号',
  `account_name` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '账户名称',
  `buyer_id` bigint NOT NULL COMMENT '负责采购员，关联 user.user_id',
  `source_type` varchar(16) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '来源：DEVELOP/REFER/OTHER',
  `tags` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '标签，逗号分隔',
  `remark` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '备注',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`supplier_id`) USING BTREE,
  UNIQUE INDEX `uk_supplier_code`(`supplier_code` ASC) USING BTREE,
  INDEX `idx_status`(`supplier_status` ASC) USING BTREE,
  INDEX `idx_buyer`(`buyer_id` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 9 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_bin COMMENT = '供应商档案表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Records of srm_supplier
-- ----------------------------
INSERT INTO `srm_supplier` VALUES (1, 'SUP3f2a9c8e', '东莞市精工五金有限公司', 'CORE', 'QUALIFIED', '广东省东莞市长安镇振安路 128 号', '陈志强', '13800138001', '中国工商银行东莞长安支行', '6222020200112345678', '东莞市精工五金有限公司', 2, 'DEVELOP', '五金件,本地化', '长期合作，交付稳定', '2026-11-28 13:41:57');
INSERT INTO `srm_supplier` VALUES (2, 'SUP7b1d4f60', '苏州华辰电子材料有限公司', 'STRATEGIC', 'QUALIFIED', '江苏省苏州市工业园区星湖街 328 号', '李敏', '13912345678', '中国建设银行苏州工业园区支行', '6217001234567890123', '苏州华辰电子材料有限公司', 2, 'REFER', '电子材料,单一来源', '关键物料独家供应', '2026-11-28 13:41:57');
INSERT INTO `srm_supplier` VALUES (3, 'SUP9a2e5c31', '深圳市恒达包装制品有限公司', 'GENERAL', 'QUALIFIED', '广东省深圳市宝安区福永街道兴业路 66 号', '王志明', '13723456789', '招商银行深圳宝安支行', '6225881234567890', '深圳市恒达包装制品有限公司', 2, 'OTHER', '包装', '常规纸箱供应', '2026-11-28 13:41:57');
INSERT INTO `srm_supplier` VALUES (4, 'SUP1c4b8d72', '佛山市南方塑胶科技有限公司', 'GENERAL', 'SUSPENDED', '广东省佛山市南海区狮山镇科技路 19 号', '刘芳', '13698765432', '中国农业银行佛山南海支行', '6228481234567890123', '佛山市南方塑胶科技有限公司', 2, 'DEVELOP', '塑胶件', '批次色差，整改中', '2026-11-28 13:41:57');
INSERT INTO `srm_supplier` VALUES (5, 'SUP5e7f2a93', '宁波市海天机械配件有限公司', 'BACKUP', 'QUALIFIED', '浙江省宁波市北仑区大港工业城 88 号', '张建华', '13567890123', '中国银行宁波北仑支行', '6217851234567890123', '宁波市海天机械配件有限公司', 2, 'REFER', '机械配件,备选', '应急替补供方', '2026-11-28 13:41:57');
INSERT INTO `srm_supplier` VALUES (6, 'SUP8d3c6b14', '广州市粤丰化工有限公司', 'GENERAL', 'BLACKLIST', '广东省广州市黄埔区科学大道 12 号', '黄伟', '13456789012', '交通银行广州黄埔支行', '6222601234567890123', '广州市粤丰化工有限公司', 2, 'OTHER', '化工原料', '严重质量问题，已列入黑名单', '2026-11-28 13:41:57');
INSERT INTO `srm_supplier` VALUES (7, 'SUP2f9a4e85', '中山市联创照明电器有限公司', 'GENERAL', 'ELIMINATED', '广东省中山市小榄镇工业大道 45 号', '周敏', '13345678901', '中国邮政储蓄银行中山小榄支行', '6217991234567890123', '中山市联创照明电器有限公司', 2, 'DEVELOP', '照明电器', '已终止合作', '2026-11-28 13:41:57');
INSERT INTO `srm_supplier` VALUES (8, 'SUP6b8d1c47', '惠州市鑫源线材有限公司', 'GENERAL', 'QUALIFIED', '广东省惠州市仲恺高新区和畅五路 8 号', '林小峰', '13234567890', '广发银行惠州分行', '6225681234567890123', '惠州市鑫源线材有限公司', 2, 'REFER', '线材', '新导入供方', '2026-11-28 13:41:57');

-- ----------------------------
-- Table structure for srm_supplier_file
-- ----------------------------
DROP TABLE IF EXISTS `srm_supplier_file`;
CREATE TABLE `srm_supplier_file`  (
  `file_id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `supplier_id` bigint NOT NULL COMMENT '供应商ID',
  `file_name` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '原始文件名',
  `file_url` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '访问地址，/profile/upload/xxx',
  `file_size` bigint NULL DEFAULT 0 COMMENT '文件大小（字节）',
  `file_type` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '文件类型（扩展名）',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '上传时间',
  PRIMARY KEY (`file_id`) USING BTREE,
  INDEX `idx_supplier`(`supplier_id` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 5 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_bin COMMENT = '供应商附件表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Records of srm_supplier_file
-- ----------------------------
INSERT INTO `srm_supplier_file` VALUES (4, 8, '供应商信息.zip', '/profile/upload/d71282464405479eb4b385d7b74a9bce_供应商信息.zip', 226, 'ZIP', '2026-11-28 15:38:14');

-- ----------------------------
-- Table structure for user
-- ----------------------------
DROP TABLE IF EXISTS `user`;
CREATE TABLE `user`  (
  `user_id` int NOT NULL AUTO_INCREMENT COMMENT '用户ID',
  `user_name` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '用户名',
  `sex` int NULL DEFAULT NULL COMMENT '用户性别(0男 1女)',
  `avatar` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NULL DEFAULT NULL COMMENT '头像',
  `password` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '密码',
  `role_id` int NOT NULL DEFAULT 2 COMMENT '角色ID',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`user_id`) USING BTREE,
  UNIQUE INDEX `user_id`(`user_id` ASC) USING BTREE,
  INDEX `fk_user_role`(`role_id` ASC) USING BTREE,
  CONSTRAINT `fk_user_role` FOREIGN KEY (`role_id`) REFERENCES `role` (`role_id`) ON DELETE CASCADE ON UPDATE RESTRICT
) ENGINE = InnoDB AUTO_INCREMENT = 3 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_bin COMMENT = '用户' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Records of user
-- ----------------------------
INSERT INTO `user` VALUES (1, 'admin', 0, NULL, 'admin', 1, '2026-01-14 11:29:43');
INSERT INTO `user` VALUES (2, '采购员', 0, NULL, '123456', 3, '2026-11-28 12:28:03');

SET FOREIGN_KEY_CHECKS = 1;
