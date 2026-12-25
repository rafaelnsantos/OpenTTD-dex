/*
 * This file is part of OpenTTD.
 * OpenTTD is free software; you can redistribute it and/or modify it under the terms of the GNU General Public License as published by the Free Software Foundation, version 2.
 * OpenTTD is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY; without even the implied warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.
 * See the GNU General Public License for more details. You should have received a copy of the GNU General Public License along with OpenTTD. If not, see <https://www.gnu.org/licenses/old-licenses/gpl-2.0>.
 */

/** @file unix_main.cpp Main entry for Unix. */

#include "../../stdafx.h"
#include "../../openttd.h"
#include "../../crashlog.h"
#include "../../core/random_func.hpp"
#include "../../string_func.h"

#include <time.h>
#include <signal.h>

#ifdef __ANDROID__
#include <SDL3/SDL_log.h>
#include <SDL3/SDL_main.h>
#include <SDL3/SDL_system.h>
#include <unistd.h>
#endif

#include "../../safeguards.h"

int CDECL main(int argc, char *argv[])
{
#ifdef __ANDROID__
	const char *internal_storage = SDL_GetAndroidInternalStoragePath();
	const char *external_storage = SDL_GetAndroidExternalStoragePath();
	if (internal_storage == nullptr || external_storage == nullptr || setenv("HOME", external_storage, 1) != 0 ||
			setenv("XDG_CONFIG_HOME", external_storage, 1) != 0 || setenv("XDG_DATA_HOME", external_storage, 1) != 0 ||
			chdir((std::string(internal_storage) + "/bundled").c_str()) != 0) {
		SDL_LogError(SDL_LOG_CATEGORY_APPLICATION, "Unable to initialize Android storage");
		return 1;
	}
#endif
	/* Make sure our arguments contain only valid UTF-8 characters. */
	std::vector<std::string_view> params;
	for (int i = 0; i < argc; ++i) {
		StrMakeValidInPlace(argv[i]);
		params.emplace_back(argv[i]);
	}

	CrashLog::InitialiseCrashLog();

	SetRandomSeed(time(nullptr));

	signal(SIGPIPE, SIG_IGN);

	return openttd_main(params);
}
