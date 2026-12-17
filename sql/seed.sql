-- =========================================================================
-- 拾光 · 校园失物招领平台 初始化演示数据
-- 默认演示账号密码均为: 123456 (BCrypt 哈希)
--   学生账号: 20230001 (林知夏) / 20230002 (陈思远)
--   管理员账号: admin001 (张老师)
-- =========================================================================

USE `campus_lost_found`;

-- 密码明文均为 123456 (Spring Security BCryptPasswordEncoder 实测生成)
INSERT INTO `sys_user` (`id`, `student_no`, `username`, `password`, `college`, `phone`, `wechat`, `role`, `credit_score`, `verified`, `status`) VALUES
(1, '20230001', '林知夏', '$2a$10$IeTxDs4e7/xMc.Uh/H9touD5izW9kC/AxDbZU.uPmu6tSj4v3ZlW2', '软件工程学院', '13800138001', 'linzhixia_cs', 'STUDENT', 98, 1, 1),
(2, '20230002', '陈思远', '$2a$10$IeTxDs4e7/xMc.Uh/H9touD5izW9kC/AxDbZU.uPmu6tSj4v3ZlW2', '计算机学院',   '13800138002', 'chensy_dev',   'STUDENT', 99, 1, 1),
(3, '20230003', '苏晚晴', '$2a$10$IeTxDs4e7/xMc.Uh/H9touD5izW9kC/AxDbZU.uPmu6tSj4v3ZlW2', '信息与通信学院','13800138003', 'suwq_2023',    'STUDENT', 96, 1, 1),
(4, 'admin001', '张老师', '$2a$10$IeTxDs4e7/xMc.Uh/H9touD5izW9kC/AxDbZU.uPmu6tSj4v3ZlW2', '学生工作处',   '13800138000', 'campus_admin', 'ADMIN',   100, 1, 1);

INSERT INTO `lost_found_item` (`id`, `user_id`, `type`, `title`, `category`, `campus_zone`, `exact_location`, `happen_time`, `description`, `verify_question`, `verify_answer`, `is_urgent`, `audit_status`, `status`) VALUES
(101, 2, 'FOUND', 'AirPods Pro 2 白色耳机（带透明保护壳）', '电子数码', '图书馆', '图书馆 3F 雁鸣湖侧靠窗自习区 32 号桌', NOW() - INTERVAL 25 MINUTE, '下午在三楼靠窗位置捡到一副 AirPods Pro 2，电量还剩一半，透明壳里有一张小贴纸，已暂存图书馆一楼总服务台，也可直接核对后归还。', '透明保护壳背面贴的贴纸是什么卡通形象？', '卡皮巴拉', 0, 'APPROVED', 'OPEN'),
(102, 1, 'LOST',  '急寻！AirPods Pro 二代蓝牙耳机', '电子数码', '图书馆', '图书馆 3F 自习区或 2F 卫生间附近', NOW() - INTERVAL 1 HOUR, '今天下午两点半离开图书馆三楼后发现耳机不见了，里面贴了一张卡皮巴拉贴纸，捡到的同学麻烦联系我，请喝奶茶！', NULL, NULL, 1, 'APPROVED', 'OPEN'),
(103, 3, 'FOUND', '校园一卡通（信息学院 · 尾号 *842）', '校园卡/证件', '润泽食堂', '润泽食堂二楼麻辣香锅窗口旁餐桌', NOW() - INTERVAL 2 HOUR, '中午吃饭时在桌角看到的，卡套是淡绿色矽胶套，卡号已做隐私脱敏处理。请失主核对姓名与学号后四位来领。', '请填写一卡通上的姓氏以及学号后四位？', '张/0842', 0, 'APPROVED', 'OPEN'),
(104, 2, 'LOST',  '黑色天堂折叠雨伞（伞柄有挂绳）', '雨伞/水杯', '教学大楼', '教学大楼 B204 阶梯教室后排', NOW() - INTERVAL 3 HOUR, '上完《计算机网络》忘记拿了，伞套还在我包里，伞柄上有银色小挂件，麻烦捡到的同学联系一下～', NULL, NULL, 0, 'APPROVED', 'OPEN'),
(105, 3, 'FOUND', '银色金属U盘 64G（带蓝色编织挂绳）', '电子数码', '信息楼', '信息楼(2) A108 讲台多媒体电脑上', NOW() - INTERVAL 4 HOUR, '课间拔下来帮忙保管的，里面似乎有课程设计 PPT。请失主说出 U 盘根目录里的一个文件夹名称以核实身份。', 'U 盘根目录里包含哪个课程或项目文件夹？', 'Web课设', 0, 'APPROVED', 'OPEN'),
(106, 2, 'FOUND', '宿舍钥匙一串（含门禁蓝卡+小熊挂件）', '钥匙/饰品', '体育馆', '体育馆北运动场羽毛球 4 号场休息凳', NOW() - INTERVAL 5 HOUR, '打完球看到落在长椅上，已放在体育馆前台失物箱，认领时可直接向管理员核对钥匙数量。', '这串钥匙上共有几把金属钥匙？', '3', 0, 'APPROVED', 'OPEN'),
(107, 1, 'FOUND', '象印保温杯（浅奶白色 480ml）', '雨伞/水杯', '顺枫食堂', '顺枫食堂一楼饮水机旁', NOW() - INTERVAL 1 DAY, '已通过平台防冒领核验，于今日上午 10:15 在食堂门口当面归还失主。', '杯底贴纸上的字母是什么？', 'L', 0, 'APPROVED', 'RESOLVED'),
(108, 3, 'LOST',  '米白色帆布托特包（内有高数教材）', '书包/文具', '润泽公寓', '润泽公寓 12 号楼楼下电动车车棚', NOW() - INTERVAL 1 DAY, '回宿舍时顺手挂在车把上忘了拿，里面有高等数学下册和一只黑色百乐笔袋，书本扉页写有名字。', NULL, NULL, 0, 'APPROVED', 'OPEN');

INSERT INTO `match_record` (`id`, `lost_item_id`, `found_item_id`, `score`, `reasons`, `status`) VALUES
(1, 102, 101, 94, JSON_ARRAY('同属「电子数码」分类', '地点高度重合：中心图书馆 3F', '时间差仅 35 分钟', '关键词命中：AirPods Pro / 贴纸'), 'ACTIVE');

INSERT INTO `item_comment` (`id`, `item_id`, `user_id`, `parent_id`, `content`) VALUES
(1, 101, 3, 0, '好人一生平安！帮顶一下让失主尽快看到。'),
(2, 107, 2, 0, '系统匹配效率真高，点赞！');

INSERT INTO `sys_notification` (`id`, `user_id`, `biz_type`, `biz_id`, `title`, `content`, `is_read`) VALUES
(1, 1, 'MATCH', 101, '智能匹配命中 94%！', '你寻找的「AirPods Pro 二代」与中心图书馆新发布的招领高度相似，点击立即核验认领。', 0),
(2, 1, 'CREDIT', 107, '校园信用分 +2', '你完成了「象印保温杯」的规范归还，校园信用分已提升至 98 分。', 1);

INSERT INTO `audit_record` (`id`, `item_id`, `trigger_type`, `reason`, `status`) VALUES
(1, 103, 'SENSITIVE_CARD', '系统检测到「校园卡/证件」类别，请管理员复核图片与卡号是否已脱敏', 'PENDING'),
(2, 102, 'HIGH_VALUE', '高价值数码产品急寻申请置顶，请管理员复核', 'PENDING');
