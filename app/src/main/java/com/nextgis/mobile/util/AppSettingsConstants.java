/*
 * Project:  NextGIS Mobile
 * Purpose:  Mobile GIS for Android.
 * Author:   Dmitry Baryshnikov (aka Bishop), bishop.dev@gmail.com
 * Author:   NikitaFeodonit, nfeodonit@yandex.com
 * Author:   Stanislav Petriakov, becomeglory@gmail.com
 * *****************************************************************************
 * Copyright (c) 2012-2018 NextGIS, info@nextgis.com
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */

package com.nextgis.mobile.util;

import com.nextgis.mobile.BuildConfig;

public interface AppSettingsConstants
{
    String AUTHORITY             = BuildConfig.providerAuth; //"com.nextgis.mobile.provider";

    /**
     * Preference key - not UI
     */
    String KEY_PREF_SHOW_LOCATION = "map_show_loc";
    String KEY_PREF_SHOW_COMPASS  = "map_show_compass";
    String KEY_PREF_MAP_ROTATION_ENABLED = "map_rotation_enabled";
    String KEY_PREF_MAP_BEARING   = "map_bearing";
    String KEY_PREF_SHOW_INFO     = "map_show_info";
    String KEY_PREF_APP_VERSION   = "app_version";
    String KEY_PREF_SHOW_SYNC     = "show_sync";
    String KEY_PREF_SYNC_ALL_PROJECTS = "sync_all_projects";
    String KEY_PREF_SYNC_AUTO_CONFLICTS = "sync_auto_conflicts";
    String KEY_PREF_SAVE_LOG      = "save_log";
    String KEY_PREF_UPDATE_CHECK  = "check_updates";
    String KEY_PREF_LAYER_BACKUP_MAX_GB = "layer_backup_max_gb";
    String KEY_PREF_PHOTO_OVERLAY_DEFAULTS_MIGRATED = "photo_overlay_defaults_enabled_v1";
    String KEY_PREF_KEEP_SCREEN_ON_DEFAULT_MIGRATED = "keep_screen_on_default_enabled_v1";

    /**
     * Preference keys - in UI
     */
    String KEY_PREF_STORAGE_SITE        = "storage_site";
    String KEY_PREF_USER_ID             = "user_id";
    String KEY_PREF_MIN_DIST_CHNG_UPD   = "min_dist_change_for_update";
    String KEY_PREF_MIN_TIME_UPD        = "min_time_beetwen_updates";
    String KEY_PREF_SW_TRACK_SRV        = "sw_track_service";
    String KEY_PREF_SW_TRACKGPX_SRV     = "sw_trackgpx_service";
    String KEY_PREF_SHOW_LAYES_LIST     = "show_layers_list";
    String KEY_PREF_SW_SENDPOS_SRV      = "sw_sendpos_service";
    String KEY_PREF_SW_ENERGY_ECO       = "sw_energy_economy";
    String KEY_PREF_TIME_DATASEND       = "time_between_datasend";
    String KEY_PREF_ACCURATE_LOC        = "accurate_coordinates_pick";
    String KEY_PREF_ACCURATE_GPSCOUNT   = "accurate_coordinates_pick_count";
    String KEY_PREF_ACCURATE_CE         = "accurate_type";
    String KEY_PREF_TILE_SIZE           = "map_tile_size";
    String KEY_PREF_COMPASS_VIBRO       = "compass_vibration";
    String KEY_PREF_COMPASS_TRUE_NORTH  = "compass_true_north";
    String KEY_PREF_COMPASS_SHOW_MAGNET = "compass_show_magnetic";
    String KEY_PREF_COMPASS_WAKE_LOCK   = "compass_wake_lock";
    String KEY_PREF_SHOW_ZOOM_CONTROLS  = "show_zoom_controls";
    String KEY_PREF_SHOW_SCALE_RULER    = "show_scale_ruler";
    String KEY_PREF_SHOW_MEASURING      = "show_ruler_measuring";
    String KEY_PREF_INTRO               = "app_intro";
    String KEY_PREF_SHOW_ZOOM           = "show_zoom_level";
    String KEY_PREF_SHOW_COMPASS_ACCURACY_SECTOR = "show_compass_accuracy_sector";

    int FIRSTSTART_DOWNLOADZOOM = 5;

    String APK_VERSION_UPDATE = "https://apps-geonical.ru/lisa-mobile";
}
