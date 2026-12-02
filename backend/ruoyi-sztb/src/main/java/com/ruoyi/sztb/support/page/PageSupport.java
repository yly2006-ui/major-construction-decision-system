package com.ruoyi.sztb.support.page;

import java.util.ArrayList;

import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import com.ruoyi.common.constant.HttpStatus;
import com.ruoyi.common.core.page.TableDataInfo;

/**
 * 列表接口「先判可见性、再查数据」时对 PageHelper 分页参数的搬运
 *
 * <p><b>矛盾出在哪</b>：分页参数由 Controller 的 {@code startPage()} 放进 ThreadLocal，
 * 而 PageHelper 的 ThreadLocal 只对<b>紧接着的那一条</b> SQL 生效，执行完即 {@code clearPage}。
 * 列表接口若在查数据之前先判可见性——否则改一下 URL 里的 ID 就能读到别单位的数据——而守卫
 * 自己就要查一次库，这条 SQL 会顶替列表查询把参数吃掉，于是<b>列表查询退化成全表</b>：
 * 前端翻到第几页都拿到同一批数据（第 1 页正常是个假象，页数一多就暴露）。
 *
 * <p><b>光把参数「装回去」是不够的</b>，那样有两个后果：
 * <ol>
 *   <li>守卫那条 SQL <b>自己也会被分页</b>。{@code selectById} 被拼上
 *       {@code LIMIT 10 OFFSET 10} 就成了「查无此记录」，于是从<b>第 2 页起</b>
 *       守卫把合法请求误判成「没有此记录」挡回去——第 1 页正常、翻页才出错。</li>
 *   <li>PageHelper 命中分页后，结果是用 {@code Page.addAll} 追加进 ThreadLocal 里那个
 *       {@code Page} 对象的，并把<b>同一个对象</b>作为查询结果返回。守卫查到的行
 *       会留在里面，装回去再查列表只是往后追加——最终拿到的是一个守卫实体与业务实体混在
 *       一起的 List，映射时直接 ClassCastException。</li>
 * </ol>
 * 所以必须先把参数<b>摘下来</b>（{@link #detachPendingPage()}），让守卫跑在一条不带分页的
 * 语句上，放行后再装回去（{@link #rearm}）。
 *
 * <p><b>越权返回那条路径也不能忘</b>：拒绝时不再执行任何 SQL，PageHelper 便没有机会自动清理，
 * 参数会留在 ThreadLocal 上<b>泄漏给同线程的下一个请求</b>（下一个请求的第一条查询会被
 * 莫名其妙地分页）。{@link #detachPendingPage()} 里已经把 {@code clearPage} 一并做掉，
 * 拒绝路径直接返回 {@link #deniedPage} 即可，不必再管。
 *
 * <p>抽成一处而不是各模块各写一遍：上面两条都是「漏了就出错、且出错时的现象离原因很远」
 * 的约定，写在同一个地方才不会有人只记住其中一条。
 *
 * <p>原为模块 04 私有的 {@code FillPageSupport}，2026-10-31 因模块 06 审定列表踩同一坑
 * （可见性查询在列表查询之前，导致翻页数据恒定）提升为公共类，两处共用一套约定。
 *
 * @author ocy
 */
public final class PageSupport
{
    private PageSupport()
    {
    }

    /**
     * 摘下当前线程待生效的分页参数，并把 ThreadLocal 清干净
     *
     * <p>调用点固定是列表方法的第一行：拿到返回值 → 判可见性 → 放行则
     * {@link #rearm} 装回，拒绝则直接返回 {@link #deniedPage}。
     *
     * @return 分页参数，没有则 null
     */
    public static Page<?> detachPendingPage()
    {
        // 必须在守卫查库之前清掉：留着的话守卫那条 SQL 会带着 LIMIT/OFFSET 跑，
        // 第 2 页起直接查不到记录被误判成越权；查出来的行还会留在同一个 Page 里污染列表
        Page<?> pending = PageHelper.getLocalPage();
        PageHelper.clearPage();
        return pending;
    }

    /**
     * 把分页参数装回去
     *
     * <p>只在守卫放行后调用，且必须紧挨着列表查询——PageHelper 只认紧接着的那一条 SQL。
     *
     * @param pendingPage {@link #detachPendingPage()} 的返回值
     */
    public static void rearm(Page<?> pendingPage)
    {
        if (pendingPage != null)
        {
            PageHelper.startPage(pendingPage.getPageNum(), pendingPage.getPageSize(), pendingPage.isCount());
        }
    }

    /**
     * 越权时的分页响应
     *
     * <p>列表接口的返回类型是 {@code TableDataInfo}，装不下 {@code R.fail}，
     * 故把同样的语义（失败码 + 中文原因）落到它的 {@code code / msg} 上。
     * 空列表 + total=0 是 fail-closed：宁可让调用方看到空页，也不吐半行数据。
     */
    public static <T> TableDataInfo<T> deniedPage(String msg)
    {
        TableDataInfo<T> data = new TableDataInfo<>(new ArrayList<>(), 0);
        data.setCode(HttpStatus.ERROR);
        data.setMsg(msg);
        return data;
    }
}
