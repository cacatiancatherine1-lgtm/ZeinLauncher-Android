package net.kdt.pojavlaunch.fragments;

import static com.zein.launcher.event.single.RefreshVersionsEvent.MODE.END;

import android.app.ActivityManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.movtery.anim.AnimPlayer;
import com.movtery.anim.animations.Animations;
import com.zein.launcher.InfoCenter;
import com.zein.launcher.R;
import com.zein.launcher.databinding.FragmentLauncherBinding;
import com.zein.launcher.event.single.AccountUpdateEvent;
import com.zein.launcher.event.single.LaunchGameEvent;
import com.zein.launcher.event.single.RefreshVersionsEvent;
import com.zein.launcher.feature.version.Version;
import com.zein.launcher.feature.version.VersionInfo;
import com.zein.launcher.feature.version.VersionsManager;
import com.zein.launcher.feature.version.utils.VersionIconUtils;
import com.zein.launcher.setting.AllSettings;
import com.zein.launcher.task.TaskExecutors;
import com.zein.launcher.ui.fragment.AboutFragment;
import com.zein.launcher.ui.fragment.AccountFragment;
import com.zein.launcher.ui.fragment.ControlButtonFragment;
import com.zein.launcher.ui.fragment.CustomBackgroundFragment;
import com.zein.launcher.ui.fragment.DownloadFragment;
import com.zein.launcher.ui.fragment.FilesFragment;
import com.zein.launcher.ui.fragment.FragmentWithAnim;
import com.zein.launcher.ui.fragment.SettingsFragment;
import com.zein.launcher.ui.fragment.VersionManagerFragment;
import com.zein.launcher.ui.fragment.VersionsListFragment;
import com.zein.launcher.ui.fragment.ZeinSkinsFragment;
import com.zein.launcher.ui.subassembly.account.AccountViewWrapper;
import com.zein.launcher.utils.ZHTools;
import com.zein.launcher.utils.anim.ViewAnimUtils;
import com.zein.launcher.utils.path.PathManager;

import net.kdt.pojavlaunch.Tools;
import net.kdt.pojavlaunch.progresskeeper.ProgressKeeper;

import org.greenrobot.eventbus.EventBus;
import org.greenrobot.eventbus.Subscribe;
import org.greenrobot.eventbus.ThreadMode;

import java.util.Locale;

public class MainMenuFragment extends FragmentWithAnim {
    public static final String TAG = "MainMenuFragment";
    private FragmentLauncherBinding binding;
    private AccountViewWrapper accountViewWrapper;

    public MainMenuFragment() {
        super(R.layout.fragment_launcher);
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentLauncherBinding.inflate(getLayoutInflater());
        accountViewWrapper = new AccountViewWrapper(this, binding.viewAccount);
        accountViewWrapper.refreshAccountInfo();
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        binding.aboutText.setText(InfoCenter.replaceName(requireActivity(), R.string.about_tab));
        binding.aboutButton.setOnClickListener(v -> ZHTools.swapFragmentWithAnim(this, AboutFragment.class, AboutFragment.TAG, null));
        binding.navHomeButton.setOnClickListener(v -> ViewAnimUtils.setViewAnim(binding.navHomeButton, Animations.Pulse));
        binding.navAccountButton.setOnClickListener(v -> ZHTools.swapFragmentWithAnim(this, AccountFragment.class, AccountFragment.TAG, null));
        binding.zeinDiscordBtn.setOnClickListener(v -> {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://discord.com")));
            } catch (Exception e) {
                Toast.makeText(requireContext(), "ZeinLauncher Community", Toast.LENGTH_SHORT).show();
            }
        });
        binding.zeinHomeSkin.setOnClickListener(v -> ZHTools.swapFragmentWithAnim(this, ZeinSkinsFragment.class, ZeinSkinsFragment.TAG, null));

        binding.navVersionsButton.setOnClickListener(v -> {
            if (!isTaskRunning()) {
                ZHTools.swapFragmentWithAnim(this, VersionsListFragment.class, VersionsListFragment.TAG, null);
            } else {
                ViewAnimUtils.setViewAnim(binding.navVersionsButton, Animations.Shake);
                TaskExecutors.runInUIThread(() -> Toast.makeText(requireContext(), R.string.version_manager_task_in_progress, Toast.LENGTH_SHORT).show());
            }
        });
        binding.navStoreButton.setOnClickListener(v -> ZHTools.swapFragmentWithAnim(this, DownloadFragment.class, DownloadFragment.TAG, null));
        binding.navSkinsButton.setOnClickListener(v -> ZHTools.swapFragmentWithAnim(this, ZeinSkinsFragment.class, ZeinSkinsFragment.TAG, null));
        binding.navSettingsButton.setOnClickListener(v -> ZHTools.swapFragmentWithAnim(this, SettingsFragment.class, SettingsFragment.TAG, null));
        binding.changeBackgroundButton.setOnClickListener(v -> ZHTools.swapFragmentWithAnim(this, CustomBackgroundFragment.class, CustomBackgroundFragment.TAG, null));

        binding.customControlButton.setOnClickListener(v -> ZHTools.swapFragmentWithAnim(this, ControlButtonFragment.class, ControlButtonFragment.TAG, null));
        binding.openMainDirButton.setOnClickListener(v -> {
            Bundle bundle = new Bundle();
            bundle.putString(FilesFragment.BUNDLE_LIST_PATH, PathManager.DIR_GAME_HOME);
            ZHTools.swapFragmentWithAnim(this, FilesFragment.class, FilesFragment.TAG, bundle);
        });
        binding.installJarButton.setOnClickListener(v -> runInstallerWithConfirmation(false));
        binding.installJarButton.setOnLongClickListener(v -> { runInstallerWithConfirmation(true); return true; });
        binding.shareLogsButton.setOnClickListener(v -> ZHTools.shareLogs(requireActivity()));

        binding.version.setOnClickListener(v -> {
            if (!isTaskRunning()) {
                ZHTools.swapFragmentWithAnim(this, VersionsListFragment.class, VersionsListFragment.TAG, null);
            } else {
                ViewAnimUtils.setViewAnim(binding.version, Animations.Shake);
                TaskExecutors.runInUIThread(() -> Toast.makeText(requireContext(), R.string.version_manager_task_in_progress, Toast.LENGTH_SHORT).show());
            }
        });
        binding.managerProfileButton.setOnClickListener(v -> {
            if (!isTaskRunning()) {
                ViewAnimUtils.setViewAnim(binding.managerProfileButton, Animations.Pulse);
                ZHTools.swapFragmentWithAnim(this, VersionManagerFragment.class, VersionManagerFragment.TAG, null);
            } else {
                ViewAnimUtils.setViewAnim(binding.managerProfileButton, Animations.Shake);
                TaskExecutors.runInUIThread(() -> Toast.makeText(requireContext(), R.string.version_manager_task_in_progress, Toast.LENGTH_SHORT).show());
            }
        });

        binding.playButton.setOnClickListener(v -> EventBus.getDefault().post(new LaunchGameEvent()));
        binding.versionName.setSelected(true);
        binding.versionInfo.setSelected(true);

        refreshCurrentVersion();
        refreshHomeSkinAndStats();
        com.zein.launcher.feature.update.ZeinUpdateManager.attach(this, binding.zeinUpdateCard, binding.updateTitle, binding.updateSubtitle, binding.updateProgress, binding.updateLaterBtn, binding.updateChangelogBtn, binding.updateNowBtn, binding.updateCheckButton);
    }

    private void refreshHomeSkinAndStats() {
        try {
            CharSequence un = binding.viewAccount.userName.getText();
            String name = (un != null && un.length() > 0) ? un.toString() : "Player";
            Drawable d = binding.viewAccount.userIcon.getDrawable();
            Bitmap bmp = null;
            if (d instanceof BitmapDrawable) {
                bmp = ((BitmapDrawable) d).getBitmap();
            } else if (d != null && d.getIntrinsicWidth() > 0 && d.getIntrinsicHeight() > 0) {
                bmp = Bitmap.createBitmap(d.getIntrinsicWidth(), d.getIntrinsicHeight(), Bitmap.Config.ARGB_8888);
                Canvas c = new Canvas(bmp);
                d.setBounds(0, 0, c.getWidth(), c.getHeight());
                d.draw(c);
            }
            binding.zeinHomeSkin.setPlayer(name, bmp);
        } catch (Throwable ignored) {}

        try {
            ActivityManager am = (ActivityManager) requireContext().getSystemService(Context.ACTIVITY_SERVICE);
            ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
            double availGb = 2.0;
            if (am != null) { am.getMemoryInfo(mi); availGb = mi.availMem / (1024.0 * 1024.0 * 1024.0); }
            Version curVer = VersionsManager.INSTANCE.getCurrentVersion();
            String verName = curVer != null ? curVer.getVersionName() : "";
            com.zein.launcher.renderer.Renderers.INSTANCE.selectSafeRendererForVersion(requireContext(), verName, AllSettings.Companion.getRenderer().getValue());
            String rend = com.zein.launcher.renderer.Renderers.INSTANCE.isCurrentRendererValid() ? com.zein.launcher.renderer.Renderers.INSTANCE.getCurrentRenderer().getRendererName() : AllSettings.Companion.getRenderer().getValue();
            binding.ramRendererInfo.setText(String.format(Locale.US, "● %.1f GB RAM available   Renderer %s", availGb, rend));
        } catch (Throwable ignored) {}
    }

    private void refreshCurrentVersion() {
        Version version = VersionsManager.INSTANCE.getCurrentVersion();
        int versionInfoVisibility;
        if (version != null) {
            binding.versionName.setText(version.getVersionName());
            VersionInfo versionInfo = version.getVersionInfo();
            if (versionInfo != null) {
                binding.versionInfo.setText(versionInfo.getInfoString());
                versionInfoVisibility = View.VISIBLE;
            } else versionInfoVisibility = View.GONE;
            new VersionIconUtils(version).start(binding.versionIcon);
            binding.managerProfileButton.setVisibility(View.VISIBLE);
        } else {
            binding.versionName.setText(R.string.version_no_versions);
            binding.managerProfileButton.setVisibility(View.GONE);
            versionInfoVisibility = View.GONE;
        }
        binding.versionInfo.setVisibility(versionInfoVisibility);
        refreshHomeSkinAndStats();
    }

    @Subscribe()
    public void event(RefreshVersionsEvent event) {
        if (event.getMode() == END) TaskExecutors.runInUIThread(this::refreshCurrentVersion);
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    public void event(AccountUpdateEvent event) {
        if (accountViewWrapper != null) accountViewWrapper.refreshAccountInfo();
        refreshHomeSkinAndStats();
    }

    @Override public void onStart() { super.onStart(); EventBus.getDefault().register(this); }
    @Override public void onStop() { super.onStop(); EventBus.getDefault().unregister(this); }

    private void runInstallerWithConfirmation(boolean isCustomArgs) {
        if (ProgressKeeper.getTaskCount() == 0) Tools.installMod(requireActivity(), isCustomArgs);
        else Toast.makeText(requireContext(), R.string.tasks_ongoing, Toast.LENGTH_LONG).show();
    }

    @Override
    public void slideIn(AnimPlayer animPlayer) {
        animPlayer.apply(new AnimPlayer.Entry(binding.launcherMenu, Animations.BounceInDown))
                .apply(new AnimPlayer.Entry(binding.playLayout, Animations.BounceInLeft))
                .apply(new AnimPlayer.Entry(binding.playButtonsLayout, Animations.BounceEnlarge));
    }

    @Override
    public void slideOut(AnimPlayer animPlayer) {
        animPlayer.apply(new AnimPlayer.Entry(binding.launcherMenu, Animations.FadeOutUp))
                .apply(new AnimPlayer.Entry(binding.playLayout, Animations.FadeOutRight))
                .apply(new AnimPlayer.Entry(binding.playButtonsLayout, Animations.BounceShrink));
    }
}
