package com.simcare.backend.modules.cases.application;
import com.simcare.backend.modules.cases.dto.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.*;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.*;
import org.springframework.stereotype.Service;
/** Strict template-based OOXML import. No macros, formula evaluation or external resources. */
@Service public class CaseDocumentService  {
    private static final String W="http://schemas.openxmlformats.org/wordprocessingml/2006/main";
    private static final String X="http://schemas.openxmlformats.org/spreadsheetml/2006/main";
    private static final String[] INFO= {
        "案例名称","所属学科","病例类型","诊断名称","关键词","教学目标","案例简介","预计时长（分钟）"
    }
    ;
    private static final String[] PATIENT= {
        "患者姓名","年龄","性别","身高（cm）","体重（kg）","民族","职业","婚姻状况","现居地","主诉","问诊背景","其他信息","现病史","既往史","个人史","家族史","过敏史"
    }
    ;
    private static final String[] HEADERS= {
        "评分维度","项目名称","满分","目标阶段序号","评分要点","满分条件","部分得分条件","不得分条件"
    }
    ;
    private static RuntimeException bad(String message) {
        return CaseService.invalid(message);
    }
    private Map<String,byte[]> unzip(FileRequest request,String extension) {
        if(!request.name.toLowerCase(Locale.ROOT).endsWith(extension))throw bad("请选择"+extension+"格式文件");
        Map<String,byte[]> files=new HashMap<>();
        int total=0,count=0;
        try(ZipInputStream zip=new ZipInputStream(new ByteArrayInputStream(CaseMediaService.decode(request)))) {
            ZipEntry e;
            byte[] buffer=new byte[8192];
            while((e=zip.getNextEntry())!=null) {
                if(++count>512)throw bad("文件包含过多内容");
                String name=e.getName();
                if(name.contains("..")||name.toLowerCase(Locale.ROOT).contains("vbaproject"))throw bad("不支持此文件内容");
                ByteArrayOutputStream bytes=new ByteArrayOutputStream();
                int n;
                while((n=zip.read(buffer))!=-1) {
                    total+=n;
                    if(total>20*1024*1024)throw bad("文件解压后超过20MB");
                    bytes.write(buffer,0,n);
                }
                if(files.put(name,bytes.toByteArray())!=null)throw bad("文件包含重复条目");
            }
        }
        catch(IOException e) {
            throw bad("无法读取文件，请使用下载的模板");
        }
        if(!files.containsKey("[Content_Types].xml"))throw bad("文件不是有效的Office文档");
        return files;
    }
    private Document xml(byte[] bytes) {
        if(bytes==null)throw bad("文档结构缺失，请使用下载的模板");
        try {
            DocumentBuilderFactory f=DocumentBuilderFactory.newInstance();
            f.setNamespaceAware(true);
            f.setFeature("http://apache.org/xml/features/disallow-doctype-decl",true);
            f.setFeature("http://xml.org/sax/features/external-general-entities",false);
            f.setFeature("http://xml.org/sax/features/external-parameter-entities",false);
            f.setXIncludeAware(false);
            f.setExpandEntityReferences(false);
            f.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD,"");
            f.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA,"");
            return f.newDocumentBuilder().parse(new ByteArrayInputStream(bytes));
        }
        catch(Exception e) {
            throw bad("文档XML格式不受支持");
        }
    }
    private String text(Element e,String namespace,String tag) {
        NodeList nodes=e.getElementsByTagNameNS(namespace,tag);
        StringBuilder s=new StringBuilder();
        for(int i=0;i<nodes.getLength();i++)s.append(nodes.item(i).getTextContent());
        if(s.length()>10000)throw bad("单个字段超过10000字");
        return s.toString().trim();
    }
    private void appendWordText(Node node, StringBuilder value) {
        if (node instanceof Element && W.equals(node.getNamespaceURI())) {
            String tag = node.getLocalName();
            if ("t".equals(tag)) { value.append(node.getTextContent()); return; }
            if ("br".equals(tag) || "cr".equals(tag)) { value.append('\n'); return; }
            if ("tab".equals(tag)) { value.append('\t'); return; }
        }
        NodeList children = node.getChildNodes();
        for (int i = 0; i < children.getLength(); i++) appendWordText(children.item(i), value);
        if (value.length() > 10000) throw bad("单个字段超过10000字");
    }
    private String wordCell(Element cell) {
        StringBuilder value = new StringBuilder();
        NodeList paragraphs = cell.getElementsByTagNameNS(W, "p");
        for (int i = 0; i < paragraphs.getLength(); i++) {
            if (i > 0) value.append('\n');
            appendWordText(paragraphs.item(i), value);
        }
        if (value.length() > 10000) throw bad("单个字段超过10000字");
        return value.toString().trim();
    }
    public CaseDraft word(FileRequest file) {
        Document doc=xml(unzip(file,".docx").get("word/document.xml"));
        Map<String,String> fields=wordFields(doc);
        if(!fields.containsKey("案例名称")||!fields.containsKey("患者姓名"))throw bad("未找到案例字段，请使用下载的Word模板");
        CaseDraft d=new CaseDraft();
        CaseDraft.Info a=d.info;
        CaseDraft.Patient b=d.patient;
        a.name=fields.get(INFO[0]);
        a.subject=fields.get(INFO[1]);
        String type=fields.get(INFO[2]);
        Map<String,String> types=new HashMap<>();
        String[] labels= {
            "内科","外科","妇产科","儿科","急诊科","其他"
        }
        ,codes= {
            "INTERNAL","SURGERY","OBGYN","PEDIATRICS","EMERGENCY","OTHER"
        }
        ;
        for(int i=0;i<labels.length;i++)types.put(labels[i],codes[i]);
        if(type!=null&&!type.isEmpty()&&!types.containsKey(type))throw bad("病例类型须为内科、外科、妇产科、儿科、急诊科或其他");
        a.type=types.get(type);
        a.diagnosis=fields.get(INFO[3]);
        a.keywords=fields.get(INFO[4]);
        a.objectives=fields.get(INFO[5]);
        a.overview=fields.get(INFO[6]);
        a.duration=number(unit(fields.get(INFO[7]), "分钟"),"预计时长",1440);
        b.name=fields.get(PATIENT[0]);
        b.age=number(unit(fields.get(PATIENT[1]), "岁"),"年龄",150);
        String sex=fields.get(PATIENT[2]);
        if(sex!=null&&!sex.isEmpty()&&!Arrays.asList("男","女","未知").contains(sex))throw bad("性别须为男、女或未知");
        b.gender=sex==null||sex.isEmpty()?null:"男".equals(sex)?1:"女".equals(sex)?2:0;
        b.height=measurement(fields.get(PATIENT[3]), "cm");
        b.weight=measurement(fields.get(PATIENT[4]), "kg");
        b.nationality=fields.get(PATIENT[5]);
        b.profession=fields.get(PATIENT[6]);
        b.maritalStatus=fields.get(PATIENT[7]);
        b.residence=fields.get(PATIENT[8]);
        b.complaint=fields.get(PATIENT[9]);
        b.background=fields.get(PATIENT[10]);
        b.information=fields.get(PATIENT[11]);
        for(String extra:new String[]{"难度等级","适用对象 / 年级","语言特点","性格特点","生命体征与体格检查综述","表达详细程度","主动提供信息","医学知识水平"})
            b.information=append(b.information,extra,fields.get(extra));
        b.illnessHistory=fields.get(PATIENT[12]);
        b.pastHistory=fields.get(PATIENT[13]);
        b.personalHistory=fields.get(PATIENT[14]);
        b.familyHistory=fields.get(PATIENT[15]);
        b.allergyHistory=fields.get(PATIENT[16]);
        for(int i=1;i<=20;i++) {
            String prefix="阶段"+i+"·";
            if(!fields.containsKey(prefix+"名称"))continue;
            String name=fields.get(prefix+"名称");
            if(name==null||name.isEmpty())continue;
            CaseDraft.Scene scene=new CaseDraft.Scene();
            scene.name=name;
            scene.status=fields.get(prefix+"患者病情");
            scene.opening=fields.get(prefix+"开场白");
            scene.teaching=fields.get(prefix+"教学参考");
            scene.teaching=append(scene.teaching,"场景名称",fields.get(prefix+"场景名称"));
            scene.teaching=append(scene.teaching,"要求保存本阶段病历",fields.get(prefix+"要求保存本阶段病历"));
            d.scenes.add(scene);
        }
        return d;
    }
    private String unit(String value,String suffix) {
        if(value==null)return null;
        return value.replaceAll("(?i)\\s*"+suffix+"$", "").trim();
    }
    private String measurement(String value,String suffix) {
        value=unit(value,suffix);
        if(value!=null&&!value.isEmpty()&&!value.matches("[0-9]{1,3}(\\.[0-9]{1,2})?"))throw bad(suffix+"必须填写数字");
        return value;
    }
    private String append(String original,String label,String value) {
        if(value==null||value.isEmpty())return original;
        String result=(original==null||original.isEmpty()?"":original+"\n")+label+"："+value;
        if(result.length()>10000)throw bad("合并后的补充信息超过10000字");
        return result;
    }
    private String canonical(String key) {
        key=key.trim().replace('(', '（').replace(')', '）');
        if("姓名".equals(key))return "患者姓名";
        if("身高（厘米）".equals(key))return "身高（cm）";
        if("体重（千克）".equals(key)||"体重（公斤）".equals(key))return "体重（kg）";
        if("年龄（岁）".equals(key))return "年龄";
        if("患者背景".equals(key)||"患者问诊背景".equals(key))return "问诊背景";
        if("患者其他信息".equals(key))return "其他信息";
        if("适用对象/年级".equals(key))return "适用对象 / 年级";
        return key;
    }
    private Map<String,String> wordFields(Document doc) {
        Map<String,String> result=new LinkedHashMap<>();
        Set<Integer> stages=new HashSet<>();
        NodeList tables=doc.getElementsByTagNameNS(W,"tbl");
        int count=0;
        for(int t=0;t<tables.getLength();t++) {
            Element table=(Element)tables.item(t);
            NodeList rows=table.getElementsByTagNameNS(W,"tr");
            String prefix="";
            for(int r=0;r<rows.getLength();r++) {
                if(++count>250)throw bad("模板行数过多");
                NodeList cells=((Element)rows.item(r)).getElementsByTagNameNS(W,"tc");
                if(cells.getLength()==1) {
                    String title=wordCell((Element)cells.item(0));
                    java.util.regex.Matcher m=java.util.regex.Pattern.compile("^场景\\s*([0-9]+)(?:\\s|　|[：:·]).*$").matcher(title);
                    if(m.matches()) {
                        int stage=number(m.group(1),"场景序号",20);
                        if(stage<1||!stages.add(stage))throw bad("场景序号重复或无效："+stage);
                        prefix="阶段"+stage+"·";
                    }
                    continue;
                }
                if(cells.getLength()!=2)continue;
                String key=canonical(wordCell((Element)cells.item(0)));
                String value=wordCell((Element)cells.item(1));
                if(!prefix.isEmpty()) {
                    if("阶段名称".equals(key))key="名称";
                    if("本阶段患者病情".equals(key))key="患者病情";
                    if("患者开场白".equals(key))key="开场白";
                    key=prefix+key;
                }
                if(result.containsKey(key))throw bad("模板字段重复："+key);
                result.put(key,Arrays.asList("未提供","未填写","待填写","—").contains(value)?null:value);
            }
        }
        return result;
    }
    private Integer number(String value,String name,int max) {
        if(value==null||value.isEmpty())return null;
        try {
            int n=Integer.parseInt(value);
            if(n<0||n>max)throw new NumberFormatException();
            return n;
        }
        catch(NumberFormatException e) {
            throw bad(name+"必须是0至"+max+"的整数");
        }
    }
    private String scoreSheet(Map<String,byte[]> files) {
        if(!files.containsKey("xl/workbook.xml"))throw bad("Excel工作簿结构缺失");
        NodeList sheets=xml(files.get("xl/workbook.xml")).getElementsByTagNameNS(X,"sheet");
        for(int i=0;i<sheets.getLength();i++) {
            Element sheet=(Element)sheets.item(i);
            if(!"评分规则".equals(sheet.getAttribute("name"))&&!"评分项目".equals(sheet.getAttribute("name")))continue;
            String id=sheet.getAttributeNS("http://schemas.openxmlformats.org/officeDocument/2006/relationships","id");
            NodeList rels=xml(files.get("xl/_rels/workbook.xml.rels")).getElementsByTagNameNS("http://schemas.openxmlformats.org/package/2006/relationships","Relationship");
            for(int j=0;j<rels.getLength();j++) {
                Element rel=(Element)rels.item(j);
                if(!id.equals(rel.getAttribute("Id")))continue;
                String target=rel.getAttribute("Target");
                if("External".equals(rel.getAttribute("TargetMode"))||target.contains(".."))throw bad("不支持外部工作表");
                return target.startsWith("/")?target.substring(1):"xl/"+target;
            }
        }
        throw bad("未找到评分规则工作表，请使用下载模板");
    }
    public List<CaseDraft.Score> excel(FileRequest file) {
        Map<String,byte[]> files=unzip(file,".xlsx");
        List<String> strings=new ArrayList<>();
        if(files.containsKey("xl/sharedStrings.xml")) {
            NodeList nodes=xml(files.get("xl/sharedStrings.xml")).getElementsByTagNameNS(X,"si");
            if(nodes.getLength()>10000)throw bad("文本条目过多");
            for(int i=0;i<nodes.getLength();i++)strings.add(text((Element)nodes.item(i),X,"t"));
        }
        Document sheet=xml(files.get(scoreSheet(files)));
        NodeList rows=sheet.getElementsByTagNameNS(X,"row");
        if(rows.getLength()>101)throw bad("最多导入100个评分项");
        List<CaseDraft.Score> result=new ArrayList<>();
        boolean header=false;
        boolean namedStages=false;
        for(int r=0;r<rows.getLength();r++) {
            Element row=(Element)rows.item(r);
            String[] values=new String[9];
            Arrays.fill(values,"");
            NodeList cells=row.getElementsByTagNameNS(X,"c");
            for(int j=0;j<cells.getLength();j++) {
                Element cell=(Element)cells.item(j);
                if(cell.getElementsByTagNameNS(X,"f").getLength()>0)throw bad("第"+(r+1)+"行包含公式，请改为实际值");
                String ref=cell.getAttribute("r");
                if(!ref.matches("[A-I][0-9]+"))throw bad("评分模板仅支持A至I列");
                int col=ref.charAt(0)-'A';
                String type=cell.getAttribute("t"),value=text(cell,X,"v");
                if("s".equals(type)) {
                    try {
                        value=strings.get(Integer.parseInt(value));
                    }
                    catch(RuntimeException e) {
                        throw bad("共享文本索引无效");
                    }
                }
                else if("inlineStr".equals(type))value=text(cell,X,"t");
                values[col]=value;
            }
            if(Arrays.stream(values).allMatch(String::isEmpty))continue;
            if(!header) {
                namedStages=Arrays.equals(new String[]{"项目名称","评分维度","满分","目标完成阶段","评分要点","满分条件","部分得分条件","不得分条件","患者安全关键项"},values);
                if(!namedStages&&!(Arrays.equals(HEADERS,Arrays.copyOf(values,8))&&values[8].isEmpty()))throw bad("评分表表头不匹配，请使用下载的Excel模板");
                header=true;
                continue;
            }
            if(values[1].isEmpty()&&values[2].isEmpty()&&values[4].isEmpty()&&values[5].isEmpty()&&values[6].isEmpty()&&values[7].isEmpty())continue;
            CaseDraft.Score s=new CaseDraft.Score();
            s.dimension=values[namedStages?1:0];
            s.name=values[namedStages?0:1];
            s.value=values[2];
            if(namedStages) {
                if(values[3].isEmpty())throw bad("第"+(r+1)+"行目标完成阶段不能为空");
                s.targetStage=values[3];
                // Keep the numeric field compatible with clients opened before named-stage import.
                s.stage=Arrays.asList("接诊","介入治疗","病房查房","出院日").indexOf(values[3])+1;
                if(!Arrays.asList("是","否").contains(values[8]))throw bad("第"+(r+1)+"行患者安全关键项须填写是或否");
                s.safetyCritical="是".equals(values[8]);
            } else {
                Integer stage=number(values[3],"第"+(r+1)+"行目标阶段",20);
                if(stage==null||stage<1)throw bad("第"+(r+1)+"行目标阶段须为1至20");
                s.stage=stage;
            }
            s.detail=values[4];
            s.full=values[5];
            s.partial=values[6];
            s.zero=values[7];
            if(s.dimension.isEmpty()||s.name.isEmpty()||s.detail.isEmpty()||!s.value.matches("[0-9]{1,3}(\\.[0-9]{1,2})?"))throw bad("第"+(r+1)+"行缺少必填字段或满分格式错误");
            result.add(s);
        }
        if(!header||result.isEmpty())throw bad("评分表没有可导入的项目");
        return result;
    }
    private String escape(String value) {
        return value.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;").replace("\"","&quot;");
    }
    private String wordRow(String key,String value) {
        return "<w:tr><w:tc><w:p><w:r><w:t>"+escape(key)+"</w:t></w:r></w:p></w:tc><w:tc><w:p><w:r><w:t>"+escape(value)+"</w:t></w:r></w:p></w:tc></w:tr>";
    }
    private String wordTable(String title) {
        return "<w:p/><w:tbl><w:tblPr><w:tblW w:w=\"9900\" w:type=\"dxa\"/></w:tblPr><w:tblGrid><w:gridCol w:w=\"2600\"/><w:gridCol w:w=\"7300\"/></w:tblGrid><w:tr><w:tc><w:tcPr><w:gridSpan w:val=\"2\"/><w:shd w:fill=\"E6EEF5\"/></w:tcPr><w:p><w:r><w:rPr><w:b/></w:rPr><w:t>"+escape(title)+"</w:t></w:r></w:p></w:tc></w:tr>";
    }
    public Map<String,String> wordTemplate() {
        return resourceTemplate("/templates/case-import-example.docx","示例文件.docx");
    }
    private Map<String,String> resourceTemplate(String path,String name) {
        try(InputStream in=getClass().getResourceAsStream(path)) {
            if(in==null)throw new IllegalStateException("模板资源缺失");
            ByteArrayOutputStream bytes=new ByteArrayOutputStream();
            byte[] buffer=new byte[8192];int n;
            while((n=in.read(buffer))!=-1)bytes.write(buffer,0,n);
            Map<String,String> result=new LinkedHashMap<>();
            result.put("name",name);
            result.put("content",Base64.getEncoder().encodeToString(bytes.toByteArray()));
            return result;
        }catch(IOException e){throw new IllegalStateException("无法读取模板",e);}
    }
    public Map<String,String> excelTemplate(List<Map<String,Object>> dimensions) {
        try(InputStream in=getClass().getResourceAsStream("/templates/score-import-example.xlsx")) {
            if(in==null)throw new IllegalStateException("评分模板资源缺失");
            ByteArrayOutputStream bytes=new ByteArrayOutputStream();
            byte[] buffer=new byte[8192];int n;
            while((n=in.read(buffer))!=-1)bytes.write(buffer,0,n);
            Map<String,String> result=new LinkedHashMap<>();
            result.put("name","示例文件.xlsx");
            result.put("content",Base64.getEncoder().encodeToString(bytes.toByteArray()));
            return result;
        }catch(IOException e){throw new IllegalStateException("无法读取评分模板",e);}
    }
    private String sheetRow(int row,String[] values) {
        StringBuilder s=new StringBuilder("<row r=\""+row+"\">");
        for(int i=0;i<values.length;i++)s.append("<c r=\"").append((char)('A'+i)).append(row).append("\" t=\"inlineStr\"><is><t>").append(escape(values[i])).append("</t></is></c>");
        return s+"</row>";
    }
    private String relationships(String target,String type) {
        return "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\"><Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/"+type+"\" Target=\""+target+"\"/></Relationships>";
    }
    private Map<String,String> base(String target,String contentType) {
        Map<String,String> f=new LinkedHashMap<>();
        f.put("[Content_Types].xml","<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\"><Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/><Default Extension=\"xml\" ContentType=\"application/xml\"/><Override PartName=\"/"+target+"\" ContentType=\""+contentType+"\"/></Types>");
        f.put("_rels/.rels",relationships(target,"officeDocument"));
        return f;
    }
    private Map<String,String> pack(String name,Map<String,String> files) {
        try {
            ByteArrayOutputStream buffer=new ByteArrayOutputStream();
            try(ZipOutputStream zip=new ZipOutputStream(buffer)) {
                for(Map.Entry<String,String> e:files.entrySet()) {
                    zip.putNextEntry(new ZipEntry(e.getKey()));
                    zip.write(("<?xml version=\"1.0\" encoding=\"UTF-8\"?>"+e.getValue()).getBytes(StandardCharsets.UTF_8));
                    zip.closeEntry();
                }
            }
            Map<String,String> result=new LinkedHashMap<>();
            result.put("name",name);
            result.put("content",Base64.getEncoder().encodeToString(buffer.toByteArray()));
            return result;
        }
        catch(IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
