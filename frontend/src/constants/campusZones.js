// 湖南工学院全量真实建筑与地图坐标（对应 public/campus-map.jpg 百分比位置）
export const CAMPUS_ZONES = [
  // 教学与实验楼群
  { zone: '教学大楼', label: '教学大楼', group: '教学与实验楼', x: 49.5, y: 40.8 },
  { zone: '社科楼', label: '社科楼', group: '教学与实验楼', x: 38.8, y: 37.5 },
  { zone: '数理楼', label: '数理楼', group: '教学与实验楼', x: 59.5, y: 37.5 },
  { zone: '外语楼', label: '外语楼', group: '教学与实验楼', x: 38.8, y: 43.8 },
  { zone: '经管楼', label: '经管楼', group: '教学与实验楼', x: 59.5, y: 43.8 },
  { zone: '安工楼(5)', label: '安工楼(5)', group: '教学与实验楼', x: 38.0, y: 50.8 },
  { zone: '建工楼(6)', label: '建工楼(6)', group: '教学与实验楼', x: 60.5, y: 50.8 },
  { zone: '电信楼(3)', label: '电信楼(3)', group: '教学与实验楼', x: 37.5, y: 55.6 },
  { zone: '机械楼(4)', label: '机械楼(4)', group: '教学与实验楼', x: 59.5, y: 55.6 },
  { zone: '材化楼(1)', label: '材化楼(1)', group: '教学与实验楼', x: 37.0, y: 60.6 },
  { zone: '信息楼', label: '信息楼(2)', group: '教学与实验楼', x: 62.5, y: 60.8 },
  { zone: '汽车工程实验室', label: '汽车实验室', group: '教学与实验楼', x: 64.5, y: 13.5 },
  { zone: '现代工程实训部', label: '工程实训部', group: '教学与实验楼', x: 78.5, y: 11.2 },
  { zone: '大学生创业园', label: '创业园/乒乓球馆', group: '教学与实验楼', x: 19.5, y: 60.8 },

  // 图书馆与运动场馆
  { zone: '图书馆', label: '图书馆', group: '图书馆与场馆', x: 49.2, y: 64.5 },
  { zone: '体育馆', label: '体育馆', group: '图书馆与场馆', x: 36.8, y: 26.2 },
  { zone: '北运动场', label: '北运动场', group: '图书馆与场馆', x: 49.0, y: 26.2 },
  { zone: '游泳馆', label: '游泳馆', group: '图书馆与场馆', x: 20.5, y: 17.5 },
  { zone: '网球场', label: '网球场', group: '图书馆与场馆', x: 20.5, y: 26.2 },
  { zone: '南运动场', label: '南运动场', group: '图书馆与场馆', x: 21.5, y: 69.8 },
  { zone: '灯光球场', label: '灯光球场', group: '图书馆与场馆', x: 17.5, y: 81.8 },

  // 食堂与宿舍生活区
  { zone: '顺枫食堂', label: '顺枫食堂', group: '食堂与生活区', x: 19.5, y: 31.8 },
  { zone: '顺枫公寓', label: '顺枫公寓(A/B区)', group: '食堂与生活区', x: 21.5, y: 47.0 },
  { zone: '润泽食堂', label: '润泽食堂', group: '食堂与生活区', x: 81.2, y: 57.2 },
  { zone: '润泽公寓', label: '润泽公寓(12-17栋)', group: '食堂与生活区', x: 81.5, y: 28.0 },
  { zone: '润泽公寓南区', label: '润泽公寓(1-11栋)', group: '食堂与生活区', x: 76.5, y: 49.0 },
  { zone: '校医院', label: '校医院/ATM', group: '食堂与生活区', x: 81.5, y: 67.5 },

  // 出入口与校园景观
  { zone: '雁鸣湖', label: '雁鸣湖', group: '出入口与景观', x: 56.0, y: 70.5 },
  { zone: '北大门', label: '北大门', group: '出入口与景观', x: 49.0, y: 9.2 },
  { zone: '南大门', label: '南大门', group: '出入口与景观', x: 49.0, y: 87.5 }
]

export const CAMPUS_ZONE_GROUPS = [
  '教学与实验楼',
  '图书馆与场馆',
  '食堂与生活区',
  '出入口与景观'
].map((group) => ({
  group,
  items: CAMPUS_ZONES.filter((z) => z.group === group)
}))
