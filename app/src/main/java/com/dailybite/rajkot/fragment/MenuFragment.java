package com.dailybite.rajkot.fragment;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.dailybite.rajkot.MainActivity;
import com.dailybite.rajkot.R;
import com.dailybite.rajkot.adapter.MenuAdapter;
import com.dailybite.rajkot.db.DailyBiteDbHelper;
import com.dailybite.rajkot.util.AssetImageLoader;
import com.dailybite.rajkot.util.MenuRefreshable;
import com.google.android.material.chip.ChipGroup;

public class MenuFragment extends Fragment implements MenuRefreshable {

    private Runnable reloadMenu;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_menu, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        MainActivity activity = (MainActivity) requireActivity();

        ImageView ivHero = view.findViewById(R.id.ivHeroThali);
        AssetImageLoader.load(requireContext(), ivHero, "dailybite.jpg");

        TextView btnHeroTiffins = view.findViewById(R.id.btnHeroTiffins);
        btnHeroTiffins.setOnClickListener(v -> activity.switchToTiffinsTab());

        reloadMenu = bindMenuSection(this, activity, view, true, null, null);
    }

    @Override
    public void refreshMenu() {
        if (reloadMenu != null && isAdded()) {
            reloadMenu.run();
        }
    }

    /**
     * Binds search, category chips (plus optional synced sticky bar), and MenuAdapter
     * RecyclerView on any screen hosting the menu section.
     */
    public static Runnable bindMenuSection(
            @NonNull Fragment fragment,
            @NonNull MainActivity activity,
            @NonNull View root,
            boolean nestedScrollingEnabled,
            @Nullable ChipGroup stickyGroup,
            @Nullable Runnable onStickySelection) {
        DailyBiteDbHelper dbHelper = activity.getDbHelper();
        final String[] state = {"Gujarati Thali", ""};
        final boolean[] syncing = {false};

        RecyclerView rvMenu = root.findViewById(R.id.rvMenu);
        rvMenu.setLayoutManager(new LinearLayoutManager(fragment.requireContext()));
        rvMenu.setNestedScrollingEnabled(nestedScrollingEnabled);

        MenuAdapter adapter = new MenuAdapter(item -> {
            dbHelper.addToCart(item);
            activity.refreshCartBadge();
            Toast.makeText(fragment.requireContext(), "✅ " + item.name + " added to cart", Toast.LENGTH_SHORT).show();
        });
        rvMenu.setAdapter(adapter);

        Runnable reload = () -> {
            String activeCategory = state[1].trim().isEmpty() ? state[0] : "All";
            adapter.setItems(dbHelper.getMenuItems(activeCategory, state[1]));
        };

        ChipGroup inlineGroup = root.findViewById(R.id.chipGroupCategories);
        inlineGroup.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (syncing[0] || checkedIds.isEmpty()) return;
            String cat = categoryForChipId(checkedIds.get(0));
            state[0] = cat;
            if (stickyGroup != null) {
                syncing[0] = true;
                stickyGroup.check(stickyChipIdForCategory(cat));
                syncing[0] = false;
            }
            reload.run();
        });

        if (stickyGroup != null) {
            stickyGroup.setOnCheckedStateChangeListener((group, checkedIds) -> {
                if (syncing[0] || checkedIds.isEmpty()) return;
                String cat = categoryForChipId(checkedIds.get(0));
                state[0] = cat;
                syncing[0] = true;
                inlineGroup.check(inlineChipIdForCategory(cat));
                syncing[0] = false;
                reload.run();
                if (onStickySelection != null) {
                    onStickySelection.run();
                }
            });
        }

        EditText etSearch = root.findViewById(R.id.etSearchMenu);
        etSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                state[1] = s.toString();
                reload.run();
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });

        reload.run();
        return reload;
    }

    private static String categoryForChipId(int id) {
        if (id == R.id.chipPunjabi || id == R.id.chipStickyPunjabi) {
            return "Punjabi Thali";
        } else if (id == R.id.chipSouth || id == R.id.chipStickySouth) {
            return "South Indian Thali";
        } else if (id == R.id.chipCombos || id == R.id.chipStickyCombos) {
            return "Fast Food Combos";
        } else if (id == R.id.chipChinese || id == R.id.chipStickyChinese) {
            return "Chinese";
        }
        return "Gujarati Thali";
    }

    private static int inlineChipIdForCategory(String category) {
        switch (category) {
            case "Punjabi Thali": return R.id.chipPunjabi;
            case "South Indian Thali": return R.id.chipSouth;
            case "Fast Food Combos": return R.id.chipCombos;
            case "Chinese": return R.id.chipChinese;
            default: return R.id.chipGujarati;
        }
    }

    private static int stickyChipIdForCategory(String category) {
        switch (category) {
            case "Punjabi Thali": return R.id.chipStickyPunjabi;
            case "South Indian Thali": return R.id.chipStickySouth;
            case "Fast Food Combos": return R.id.chipStickyCombos;
            case "Chinese": return R.id.chipStickyChinese;
            default: return R.id.chipStickyGujarati;
        }
    }
}
