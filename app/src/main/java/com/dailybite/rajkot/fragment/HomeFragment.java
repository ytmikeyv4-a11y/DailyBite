package com.dailybite.rajkot.fragment;

import android.animation.Animator;
import android.animation.ObjectAnimator;
import android.animation.PropertyValuesHolder;
import android.animation.ValueAnimator;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.LinearInterpolator;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.widget.NestedScrollView;
import androidx.fragment.app.Fragment;

import com.dailybite.rajkot.MainActivity;
import com.dailybite.rajkot.R;
import com.dailybite.rajkot.util.AssetImageLoader;
import com.dailybite.rajkot.util.MenuRefreshable;
import com.google.android.material.chip.ChipGroup;

import java.util.ArrayList;
import java.util.List;

/**
 * Animated Home Hero screen shown right after SplashActivity,
 * mirroring the floating thali + rotating dish orbit from DailyBite.
 */
public class HomeFragment extends Fragment implements MenuRefreshable {

    private final List<Animator> runningAnimators = new ArrayList<>();
    private Runnable reloadMenu;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_home, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        MainActivity activity = (MainActivity) requireActivity();

        ImageView ivHero = view.findViewById(R.id.ivHomeHero);
        ImageView ivOrbit1 = view.findViewById(R.id.ivOrbit1);
        ImageView ivOrbit2 = view.findViewById(R.id.ivOrbit2);
        ImageView ivOrbit3 = view.findViewById(R.id.ivOrbit3);
        ImageView ivOrbit4 = view.findViewById(R.id.ivOrbit4);

        AssetImageLoader.load(requireContext(), ivHero, "dailybite.jpg");
        AssetImageLoader.load(requireContext(), ivOrbit1, "royal-gujarati-thali.jpg");
        AssetImageLoader.load(requireContext(), ivOrbit2, "pizza-combo.jpg");
        AssetImageLoader.load(requireContext(), ivOrbit3, "chinese-noodles.jpg");
        AssetImageLoader.load(requireContext(), ivOrbit4, "south-indian-dosa.jpg");

        TextView tvHeroTitle = view.findViewById(R.id.tvHeroTitle);
        String headline = "Rajkot's Fresh\nDaily Meals &\nDoorstep Bites.";
        SpannableString spannable = new SpannableString(headline);
        int start = headline.indexOf("Daily Meals");
        if (start >= 0) {
            int end = start + "Daily Meals".length();
            spannable.setSpan(
                    new ForegroundColorSpan(ContextCompat.getColor(requireContext(), R.color.yolk)),
                    start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            spannable.setSpan(
                    new StyleSpan(Typeface.BOLD_ITALIC),
                    start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        tvHeroTitle.setText(spannable);

        NestedScrollView nsvHome = view.findViewById(R.id.nsvHome);
        View menuSection = view.findViewById(R.id.llHomeMenuSection);
        View inlineChips = view.findViewById(R.id.hsvInlineCategories);
        View stickyBar = view.findViewById(R.id.llStickyCategories);
        ChipGroup stickyGroup = view.findViewById(R.id.chipGroupSticky);

        view.findViewById(R.id.btnExploreMenu).setOnClickListener(v ->
                nsvHome.post(() -> nsvHome.smoothScrollTo(0, menuSection.getTop())));
        view.findViewById(R.id.btnHomeTiffins).setOnClickListener(v -> activity.switchToTiffinsTab());
        view.findViewById(R.id.cardBadgeLocation).setOnClickListener(v -> activity.switchToLocationTab());

        nsvHome.setOnScrollChangeListener((NestedScrollView.OnScrollChangeListener) (v, scrollX, scrollY, oldScrollX, oldScrollY) -> {
            int stickyThreshold = menuSection.getTop() + inlineChips.getTop();
            boolean showSticky = scrollY >= stickyThreshold && stickyThreshold > 0;
            int targetVis = showSticky ? View.VISIBLE : View.GONE;
            if (stickyBar.getVisibility() != targetVis) {
                stickyBar.setVisibility(targetVis);
            }
        });

        reloadMenu = MenuFragment.bindMenuSection(this, activity, view, false, stickyGroup, () -> {
            int stickyThreshold = menuSection.getTop() + inlineChips.getTop();
            if (nsvHome.getScrollY() > stickyThreshold) {
                nsvHome.post(() -> nsvHome.scrollTo(0, stickyThreshold));
            }
        });
        startHeroAnimations(view);
    }

    @Override
    public void refreshMenu() {
        if (reloadMenu != null && isAdded()) {
            reloadMenu.run();
        }
    }

    private void startHeroAnimations(@NonNull View root) {
        /* 1. Pulsing yolk dot inside eyebrow badge */
        View pulseDot = root.findViewById(R.id.vPulseDot);
        ObjectAnimator pulseAnim = ObjectAnimator.ofPropertyValuesHolder(
                pulseDot,
                PropertyValuesHolder.ofFloat("scaleX", 1f, 1.75f),
                PropertyValuesHolder.ofFloat("scaleY", 1f, 1.75f),
                PropertyValuesHolder.ofFloat("alpha", 1f, 0.35f)
        );
        pulseAnim.setDuration(900);
        pulseAnim.setRepeatCount(ValueAnimator.INFINITE);
        pulseAnim.setRepeatMode(ValueAnimator.REVERSE);
        pulseAnim.start();
        runningAnimators.add(pulseAnim);

        /* 2. Floating center thali image */
        View centerCard = root.findViewById(R.id.cardHeroCenter);
        float floatOffset = dpToPx(12);
        ObjectAnimator floatAnim = ObjectAnimator.ofFloat(
                centerCard, "translationY", 0f, -floatOffset);
        floatAnim.setDuration(1550);
        floatAnim.setInterpolator(new AccelerateDecelerateInterpolator());
        floatAnim.setRepeatCount(ValueAnimator.INFINITE);
        floatAnim.setRepeatMode(ValueAnimator.REVERSE);
        floatAnim.start();
        runningAnimators.add(floatAnim);

        /* 3. Continuous 360-degree dish orbit + counter-rotation to keep thumbnails upright */
        View orbitContainer = root.findViewById(R.id.flOrbitContainer);
        ObjectAnimator orbitAnim = ObjectAnimator.ofFloat(orbitContainer, "rotation", 0f, 360f);
        orbitAnim.setDuration(18000);
        orbitAnim.setInterpolator(new LinearInterpolator());
        orbitAnim.setRepeatCount(ValueAnimator.INFINITE);
        orbitAnim.start();
        runningAnimators.add(orbitAnim);

        int[] orbitCardIds = {R.id.cardOrbit1, R.id.cardOrbit2, R.id.cardOrbit3, R.id.cardOrbit4};
        for (int cardId : orbitCardIds) {
            View orbitCard = root.findViewById(cardId);
            ObjectAnimator counterAnim = ObjectAnimator.ofFloat(orbitCard, "rotation", 0f, -360f);
            counterAnim.setDuration(18000);
            counterAnim.setInterpolator(new LinearInterpolator());
            counterAnim.setRepeatCount(ValueAnimator.INFINITE);
            counterAnim.start();
            runningAnimators.add(counterAnim);
        }

        /* 4. Staggered slide-up + fade-in entrance */
        View stage = root.findViewById(R.id.flHeroStage);
        stage.setAlpha(0f);
        stage.setScaleX(0.92f);
        stage.setScaleY(0.92f);
        stage.animate()
                .alpha(1f)
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(600)
                .setInterpolator(new DecelerateInterpolator())
                .start();

        int[] revealIds = {
                R.id.llHeroEyebrow,
                R.id.tvHeroTitle,
                R.id.tvHeroSub,
                R.id.llHeroActions,
                R.id.llTrustBadges,
                R.id.cardAvailabilityStrip,
                R.id.llStatsRow1
        };
        float slideOffset = dpToPx(22);
        for (int i = 0; i < revealIds.length; i++) {
            View target = root.findViewById(revealIds[i]);
            target.setAlpha(0f);
            target.setTranslationY(slideOffset);
            target.animate()
                    .alpha(1f)
                    .translationY(0f)
                    .setStartDelay(120L + (i * 80L))
                    .setDuration(500)
                    .setInterpolator(new DecelerateInterpolator())
                    .start();
        }
    }

    private float dpToPx(int dp) {
        return dp * getResources().getDisplayMetrics().density;
    }

    @Override
    public void onDestroyView() {
        for (Animator animator : runningAnimators) {
            animator.cancel();
        }
        runningAnimators.clear();
        super.onDestroyView();
    }
}
