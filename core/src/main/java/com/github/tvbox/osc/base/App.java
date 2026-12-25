package com.github.tvbox.osc.base;

import android.app.Activity;

import androidx.multidex.MultiDexApplication;

import com.github.tvbox.osc.bean.VodInfo;
import com.github.tvbox.osc.data.AppDataManager;
import com.github.tvbox.osc.server.ControlManager;
import com.github.tvbox.osc.util.AppManager;
import com.github.tvbox.osc.util.DiagnosticLogger;
import com.github.tvbox.osc.util.EpgUtil;
import com.github.tvbox.osc.util.FileUtils;
import com.github.tvbox.osc.util.HawkConfig;
import com.github.tvbox.osc.util.LOG;
import com.github.tvbox.osc.util.OkGoHelper;
import com.github.tvbox.osc.util.PlayerHelper;
import com.orhanobut.hawk.Hawk;
import com.p2p.P2PClass;
import com.whl.quickjs.android.QuickJSLoader;
import com.github.catvod.crawler.JsLoader;

/**
 * @author pj567
 * @date :2020/12/17
 * @description:
 */
public class App extends MultiDexApplication {
    private static App instance;

    private static P2PClass p;
    public static String burl;
    private static String dashData;

    @Override
    public void onCreate() {
        super.onCreate();
        instance = this;
        // 尽早安装崩溃日志兜底，确保初始化流程里出的问题也能被记录下来
        DiagnosticLogger.init(this);
        initParams();
        onPreferencesReady();
        // OKGo
        OkGoHelper.init(); //台标获取
        // 初始化Web服务器
        ControlManager.init(this);
        //初始化数据库
        AppDataManager.init();
        // 非首帧必需的磁盘活不在 Application.onCreate 主线程同步跑：
        // 播放缓存清理（递归删目录）后台立即做，赶在起播前清完；
        // EPG 映射表解析（100KB JSON）只有直播用，再延后几秒低优先级做，
        // 不与首页快照/接口配置抢 IO。EpgUtil.getEpgInfo 首次调用会同步补初始化，
        // 用户抢先进直播也不缺数据（init 本身 synchronized，不会重复解析）。
        new Thread(FileUtils::cleanPlayerCache, "startup-deferred").start();
        Thread epgThread = new Thread(() -> {
            try {
                Thread.sleep(3_500);
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
            }
            EpgUtil.init();
        }, "epg-deferred");
        epgThread.setPriority(Thread.MIN_PRIORITY);
        epgThread.start();
        onClientCreate();
    }

    // 各客户端模块在这里做自己的界面初始化
    protected void onClientCreate() {
    }

    /** Clients may start independent background work once Hawk is available. */
    protected void onPreferencesReady() {
    }

    private void initParams() {
        // Hawk
        Hawk.init(this).build();
        Hawk.put(HawkConfig.DEBUG_OPEN, false);
        Hawk.put(HawkConfig.PLAYER_IS_LIVE, false);
        if (!Hawk.contains(HawkConfig.PLAY_TYPE)) {
            Hawk.put(HawkConfig.PLAY_TYPE, 2);
        } else if (Hawk.get(HawkConfig.PLAY_TYPE, 2) == 0) {
            Hawk.put(HawkConfig.PLAY_TYPE, 2);
        }
        // 详细运行日志默认关闭：排查爬虫源 / 接口问题时用户自己去「设置 → 日志与诊断」打开
        if (!Hawk.contains(HawkConfig.DIAGNOSTIC_LOG_VERBOSE)) Hawk.put(HawkConfig.DIAGNOSTIC_LOG_VERBOSE, false);
    }

    public static App getInstance() {
        return instance;
    }

    @Override
    public void onTerminate() {
        super.onTerminate();
        if (com.github.tvbox.osc.security.ExecutionGuard.available("quickjs")) JsLoader.destroy();
    }


    private VodInfo vodInfo;
    public void setVodInfo(VodInfo vodinfo){
        this.vodInfo = vodinfo;
    }
    public VodInfo getVodInfo(){
        return this.vodInfo;
    }

    public static P2PClass getp2p() {
        try {
            if (p == null) {
                p = new P2PClass(FileUtils.getExternalCachePath());
            }
            return p;
        } catch (Exception e) {
            LOG.e(e.toString());
            return null;
        }
    }

    public Activity getCurrentActivity() {
        return AppManager.getInstance().currentActivity();
    }

    public void setDashData(String data) {
        dashData = data;
    }
    public String getDashData() {
        return dashData;
    }
}
