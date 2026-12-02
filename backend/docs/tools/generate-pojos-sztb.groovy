import com.intellij.database.model.DasTable
import com.intellij.database.util.Case
import com.intellij.database.util.DasUtil

// 业务包名（按需修改）
packageName = "com.ruoyi.sztb"

// 审计字段：由 SztbMetaObjectHandler 自动填充（见 ruoyi-framework 的 config）
// 规则：实体中加 @TableField(fill=...)；Create/Update/Query 输入 DTO 排除；Vo 保留用于展示
def AUDIT_FIELDS = ["createBy", "createTime", "updateBy", "updateTime"] as Set

// 审计字段对应的 fill 策略：createBy/createTime 仅插入时填充；updateBy/updateTime 插入+更新都填充
def FILL_STRATEGY = [
        "createBy"  : "FieldFill.INSERT",
        "createTime": "FieldFill.INSERT",
        "updateBy"  : "FieldFill.INSERT_UPDATE",
        "updateTime": "FieldFill.INSERT_UPDATE"
]

typeMapping = [
        (~/(?i)tinyint|bit/)              : "Integer",
        (~/(?i)int/)                      : "Integer",
        (~/(?i)bigint/)                   : "Long",
        (~/(?i)float|double|decimal|real/): "Double",
        (~/(?i)datetime|timestamp/)       : "Date",
        (~/(?i)date/)                     : "Date",
        (~/(?i)time/)                     : "Date",
        (~/(?i)/)                         : "String"
]

// 脚本从这边开始执行的
FILES.chooseDirectoryAndSave("Choose directory", "Choose where to store generated files") { dir ->
    SELECTION.filter { it instanceof DasTable }.each { generate(it, dir) }
}

def generate(table, dir) {
    def className = javaName(table.getName(), true)
    def path = javaName(table.getName(), false)
    def fields = calcFields(table)
    def tableComment = table.getComment() ?: table.getName()
    // 创建实体类java文件
    new File(dir, "/domain/entity/" + className + ".java").withPrintWriter("UTF-8") { out -> generateEntity(out, className, fields, tableComment) }
    // controller
    new File(dir, "/controller/" + className + "Controller.java").withPrintWriter("UTF-8") { out -> generateController(out, path, className + "Controller", tableComment) }
    // mapper
    new File(dir, "/mapper/" + className + "Mapper.java").withPrintWriter("UTF-8") { out -> generateMapper(out, className) }
    // IService
    new File(dir, "/service/" + "I" + className + "Service.java").withPrintWriter("UTF-8") { out -> generateIService(out, className) }
    // ServiceImpl
    new File(dir, "/service/impl/" + className + "ServiceImpl.java").withPrintWriter("UTF-8") { out -> generateServiceImpl(out, className) }
    // create实体类（排除审计字段）
    new File(dir, "/domain/param/create/" + className + "Create.java").withPrintWriter("UTF-8") { out -> generateParams(out, className, fields, "create", tableComment) }
    // query实体类（排除审计字段）
    new File(dir, "/domain/param/query/" + className + "Query.java").withPrintWriter("UTF-8") { out -> generateParams(out, className, fields, "query", tableComment) }
    // update实体类（排除审计字段）
    new File(dir, "/domain/param/update/" + className + "Update.java").withPrintWriter("UTF-8") { out -> generateParams(out, className, fields, "update", tableComment) }
    // vo实体类（保留全部字段，用于展示）
    new File(dir, "/domain/vo/" + className + "Vo.java").withPrintWriter("UTF-8") { out -> generateVo(out, className + "Vo", fields, tableComment) }
}

// 生成实体类java文件的
def generateEntity(out, className, fields, tableComment) {
    out.println "package ${packageName}.domain.entity;"
    out.println ""
    out.println "import lombok.AllArgsConstructor;"
    out.println "import lombok.Data;"
    out.println "import lombok.NoArgsConstructor;"
    out.println "import java.util.Date;"
    out.println "import com.baomidou.mybatisplus.annotation.FieldFill;"
    out.println "import com.baomidou.mybatisplus.annotation.IdType;"
    out.println "import com.baomidou.mybatisplus.annotation.TableField;"
    out.println "import com.baomidou.mybatisplus.annotation.TableId;"
    out.println "import io.swagger.v3.oas.annotations.media.Schema;"
    out.println ""
    out.println "@Data"
    out.println "@AllArgsConstructor"
    out.println "@NoArgsConstructor"
    out.println "@Schema(description = \"${tableComment}\")"
    out.println "public class $className {"
    out.println ""
    fields.each() {
        if (it.primaryKey) out.println "    @TableId(type = IdType.AUTO)"
        if (FILL_STRATEGY.containsKey(it.name)) out.println "    @TableField(fill = ${FILL_STRATEGY[it.name]})"
        out.println "    @Schema(description = \"${it.comment}\")"
        out.println "    private ${it.type} ${it.name};"
        out.println ""
    }
    out.println ""
    out.println "}"
}

// 生成参数实体类java文件的（create/query/update，排除审计字段）
def generateParams(out, className, fields, packNum, tableComment) {
    out.println "package ${packageName}.domain.param.${packNum};"
    out.println ""
    out.println "import lombok.AllArgsConstructor;"
    out.println "import lombok.Data;"
    out.println "import lombok.NoArgsConstructor;"
    out.println "import java.util.Date;"
    out.println "import io.swagger.v3.oas.annotations.media.Schema;"
    out.println ""
    out.println "@Data"
    out.println "@AllArgsConstructor"
    out.println "@NoArgsConstructor"
    out.println "@Schema(description = \"${tableComment}${paramDesc(packNum)}\")"
    out.println "public class $className${javaName(packNum, true)} {"
    out.println ""
    fields.findAll { !AUDIT_FIELDS.contains(it.name) }.each() {
        out.println "    @Schema(description = \"${it.comment}\")"
        out.println "    private ${it.type} ${it.name};"
        out.println ""
    }
    out.println ""
    out.println "}"
}

// 生成实体类vo文件的（保留全部字段，用于展示）
def generateVo(out, className, fields, tableComment) {
    out.println "package ${packageName}.domain.vo;"
    out.println ""
    out.println "import lombok.AllArgsConstructor;"
    out.println "import lombok.Data;"
    out.println "import lombok.NoArgsConstructor;"
    out.println "import java.util.Date;"
    out.println "import io.swagger.v3.oas.annotations.media.Schema;"
    out.println ""
    out.println "@Data"
    out.println "@AllArgsConstructor"
    out.println "@NoArgsConstructor"
    out.println "@Schema(description = \"${tableComment}视图对象\")"
    out.println "public class $className {"
    out.println ""
    fields.each() {
        out.println "    @Schema(description = \"${it.comment}\")"
        out.println "    private ${it.type} ${it.name};"
        out.println ""
    }
    out.println ""
    out.println "}"
}

// 生成controller代码
def generateController(out, path, name, tableComment) {
    out.println "package ${packageName}.controller;"
    out.println ""
    out.println "import io.swagger.v3.oas.annotations.tags.Tag;"
    out.println "import org.springframework.web.bind.annotation.RequestMapping;"
    out.println "import org.springframework.web.bind.annotation.RestController;"
    out.println ""
    out.println "@Tag(name = \"${tableComment}模块\")"
    out.println "@RestController"
    out.println "@RequestMapping(\"/${path}\")"
    out.println "public class ${name} {"
    out.println ""
    out.println "}"
}

// 生成mapper代码
def generateMapper(out, name) {
    out.println "package ${packageName}.mapper;"
    out.println ""
    out.println "import com.baomidou.mybatisplus.core.mapper.BaseMapper;"
    out.println "import ${packageName}.domain.entity.${name};"
    out.println "import org.springframework.stereotype.Repository;"
    out.println ""
    out.println "@Repository"
    out.println "public interface ${name}Mapper extends BaseMapper<${name}> {"
    out.println ""
    out.println "}"
}

// 生成IService代码
def generateIService(out, name) {
    out.println "package ${packageName}.service;"
    out.println ""
    out.println "import com.baomidou.mybatisplus.extension.service.IService;"
    out.println "import ${packageName}.domain.entity.${name};"
    out.println ""
    out.println "public interface I${name}Service extends IService<${name}> {"
    out.println ""
    out.println "}"
}

// 生成ServiceImpl代码
def generateServiceImpl(out, name) {
    out.println "package ${packageName}.service.impl;"
    out.println ""
    out.println "import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;"
    out.println "import ${packageName}.domain.entity.${name};"
    out.println "import ${packageName}.mapper.${name}Mapper;"
    out.println "import ${packageName}.service.I${name}Service;"
    out.println "import org.springframework.stereotype.Service;"
    out.println ""
    out.println "@Service"
    out.println "public class ${name}ServiceImpl extends ServiceImpl<${name}Mapper, ${name}> implements I${name}Service {"
    out.println ""
    out.println "}"
}

// 参数类说明文案
def paramDesc(packNum) {
    switch (packNum) {
        case "create": return "新增参数"
        case "update": return "更新参数"
        case "query": return "查询参数"
        default: return "参数"
    }
}

def calcFields(table) {
    // 加载当前数据库主键
    def primaryKey = ""
    def prKey = DasUtil.getPrimaryKey(table);
    if (prKey != null) {
        def keyRef = prKey.getColumnsRef();
        if (keyRef != null) {
            def it = keyRef.iterate();
            while (it.hasNext()) {
                primaryKey = it.next();
            }
            primaryKey = javaName(primaryKey, false);
        }
    }

    DasUtil.getColumns(table).reduce([]) { fields, col ->
        def spec = Case.LOWER.apply(col.getDataType().getSpecification())
        def typeStr = typeMapping.find { p, t -> p.matcher(spec).find() }.value
        def name = javaName(col.getName(), false)
        fields += [[
                           name        : name, // 名称
                           type        : typeStr, // 类型
                           comment     : col.getComment() ?: "", // 注释
                           nullable    : !col.isNotNull(), // 是否可以为NULL
                           primaryKey  : name.equals(primaryKey), // 是否是主键
                           defaultValue: col.getDefault() // 默认值
                   ]]
    }
}

// 把下划线转化为驼峰
def javaName(str, capitalize) {
    def s = com.intellij.psi.codeStyle.NameUtil.splitNameIntoWords(str)
            .collect { Case.LOWER.apply(it).capitalize() }
            .join("")
            .replaceAll(/[^\p{javaJavaIdentifierPart}[_]]/, "_")
    capitalize || s.length() == 1 ? s : Case.LOWER.apply(s[0]) + s[1..-1]
}
