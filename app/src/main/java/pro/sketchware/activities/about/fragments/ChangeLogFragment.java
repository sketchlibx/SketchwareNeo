package pro.sketchware.activities.about.fragments;

import android.content.Context;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;

import com.google.gson.Gson;

import pro.sketchware.activities.about.adapters.ChangeLogAdapter;
import pro.sketchware.activities.about.models.ReleaseChangelog;
import pro.sketchware.databinding.FragmentAboutAppBinding;
import pro.sketchware.utility.Network;

public class ChangeLogFragment extends Fragment {
    private static final String CHANGELOG_URL = "https://raw.githubusercontent.com/sketchlibx/SketchwareNeo/refs/heads/host/changelog.json";
    private static final String CACHE_KEY = "releaseChangelogData";

    private FragmentAboutAppBinding binding;
    private boolean viewActive;

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        binding = FragmentAboutAppBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewActive = true;
        binding.progress.setVisibility(View.VISIBLE);
        binding.emptyState.setVisibility(View.GONE);
        binding.list.setVisibility(View.GONE);
        loadChangelog();
    }

    private void loadChangelog() {
        new Network().get(CHANGELOG_URL, response -> {
            if (!viewActive || binding == null) return;
            if (response != null && renderChangelog(response, true)) return;

            String cached = requireContext().getSharedPreferences("AppData", Context.MODE_PRIVATE)
                    .getString(CACHE_KEY, null);
            if (cached != null && renderChangelog(cached, false)) return;

            showEmptyState(response == null
                    ? "Couldn't load the changelog. Check your connection and try again later."
                    : "The changelog data couldn't be read.");
        });
    }

    private boolean renderChangelog(String json, boolean cacheResponse) {
        try {
            ReleaseChangelog data = new Gson().fromJson(json, ReleaseChangelog.class);
            if (data == null || data.releases == null || data.releases.isEmpty()) return false;
            if (cacheResponse) {
                requireContext().getSharedPreferences("AppData", Context.MODE_PRIVATE)
                        .edit().putString(CACHE_KEY, json).apply();
            }
            binding.progress.setVisibility(View.GONE);
            binding.emptyState.setVisibility(View.GONE);
            binding.list.setAdapter(new ChangeLogAdapter(data.releases));
            binding.list.setVisibility(View.VISIBLE);
            return true;
        } catch (Exception exception) {
            return false;
        }
    }

    private void showEmptyState(String message) {
        if (binding == null) return;
        binding.progress.setVisibility(View.GONE);
        binding.list.setVisibility(View.GONE);
        binding.emptyState.setText(message);
        binding.emptyState.setVisibility(View.VISIBLE);
    }

    @Override
    public void onDestroyView() {
        viewActive = false;
        binding = null;
        super.onDestroyView();
    }
}
