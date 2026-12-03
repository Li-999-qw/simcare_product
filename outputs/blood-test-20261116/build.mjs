import fs from 'node:fs/promises';
import { fileURLToPath } from 'node:url';
import { Workbook, SpreadsheetFile } from '@oai/artifact-tool';
const rows = [
['项目名称','缩写','结果','单位','参考区间'],
['白细胞计数','WBC',12.6,'10^9/L','3.5-9.5'],
['中性粒细胞百分比','NEUT%',82,'%','40-75'],
['淋巴细胞百分比','LYMPH%',11,'%','20-50'],
['单核细胞百分比','MONO%',5,'%','3-10'],
['嗜酸性粒细胞百分比','EO%',1.5,'%','0.4-8.0'],
['嗜碱性粒细胞百分比','BASO%',0.5,'%','0-1.0'],
['中性粒细胞绝对值','NEUT#',10.33,'10^9/L','1.8-6.3'],
['淋巴细胞绝对值','LYMPH#',1.39,'10^9/L','1.1-3.2'],
['单核细胞绝对值','MONO#',0.63,'10^9/L','0.1-0.6'],
['嗜酸性粒细胞绝对值','EO#',0.19,'10^9/L','0.02-0.52'],
['嗜碱性粒细胞绝对值','BASO#',0.06,'10^9/L','0-0.06'],
['红细胞计数','RBC',4.65,'10^12/L','4.3-5.8'],
['血红蛋白','HGB',142,'g/L','130-175'],
['红细胞压积','HCT',42.3,'%','40-50'],
['平均红细胞体积','MCV',91,'fL','82-100'],
['平均红细胞血红蛋白含量','MCH',30.5,'pg','27-34'],
['平均红细胞血红蛋白浓度','MCHC',336,'g/L','316-354'],
['红细胞分布宽度变异系数','RDW-CV',13.2,'%','11-16'],
['红细胞分布宽度标准差','RDW-SD',42,'fL','35-56'],
['血小板计数','PLT',226,'10^9/L','125-350'],
['平均血小板体积','MPV',10.2,'fL','6.5-12.0'],
['血小板分布宽度','PDW',13.5,'%','9-17'],
['血小板压积','PCT',0.23,'%','0.10-0.35'],
];
const workbook = Workbook.create();
const sheet = workbook.worksheets.add('血常规模拟数据');
sheet.showGridLines = false;
sheet.getRange('A1:E24').values = rows;
sheet.getRange('A1:E24').format.font.name = 'Microsoft YaHei';
sheet.getRange('A1:E24').format.font.size = 11;
sheet.getRange('A1:E24').format.rowHeight = 24;
sheet.getRange('A1:E24').format.verticalAlignment = 'center';
for (const [col,width] of [['A',36],['B',16],['C',12],['D',15],['E',20]]) sheet.getRange(`${col}1:${col}24`).format.columnWidth = width;
sheet.getRange('A1:E1').format.fill = '#233B50';
sheet.getRange('A1:E1').format.font.color = '#FFFFFF';
sheet.getRange('A1:E1').format.font.bold = true;
sheet.getRange('A1:E1').format.rowHeight = 30;
sheet.getRange('A1:E1').format.horizontalAlignment = 'center';
sheet.getRange('C2:C24').setNumberFormat('General');
sheet.getRange('E2:E24').setNumberFormat('@');
for (let row = 2; row <=24; row+=2) sheet.getRange(`A${row}:E${row}`).format.fill = '#F0F5F8';
sheet.freezePanes.freezeRows(1);
workbook.recalculate();
console.log((await workbook.inspect({kind:'table',range:'血常规模拟数据!A1:E5',include:'values',tableMaxRows:5,tableMaxCols:5})).ndjson);
await (await SpreadsheetFile.exportXlsx(workbook)).save(fileURLToPath(new URL('./血常规_检验导入测试.xlsx',import.meta.url)));
const image = await workbook.render({sheetName:'血常规模拟数据',range:'A1:E24',scale:1.5});
await fs.writeFile(new URL('./preview.png',import.meta.url),new Uint8Array(await image.arrayBuffer()));
