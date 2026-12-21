@echo off
:: Git AIO - All In One Git helper
echo Starting Git AIO...

:: Change to this batch file's directory
cd /d "%~dp0"
echo Current directory: %CD%

:: Verify we're in a git repo root
if not exist .git (
    echo Error: Not a git repository root.
    echo Expected location: C:\Users\dinhv\IdeaProjects\Ryause
    pause
    exit /b 1
)
echo Found git repo.

:: Set repo paths relative to this directory
set "REPO_OPENB4=."
set "REPO_OFFICIAL_SITE=..\Ryause Official Site"
set "REPO_COMMUNITY_PROFILES=..\Ryause Community Profiles"
set "REPO_DISCORD_BOT=..\Ryause Discord Bot"
set "REPO_OFFICIAL_PROFILE=..\Ryause Official Profile"
set "REPO_TICKET_BOT=..\Ryause\Ticket\Bot"

:: basic color setup
setlocal enabledelayedexpansion
set "CC=!ESC[!"
set "CR=!CCm!"
set "CG=!CC;02m!"
set "CY=!CC;03m!"
set "CRed=!CC;01m!"
set "CReset=!CC;0m!"

echo.
echo Git AIO ready.
echo.
echo   I. What repo
echo   [1] OpenB4
echo   [2] Ryause Official Site
echo   [3] Ryause Community Profiles
echo   [4] Ryause Discord Bot
echo   [5] Ryause Official Profile
echo   [6] Ryause Ticket Bot (submodule)
echo.
echo   [0] Back
echo.
set /p "repo_choice=Enter repo number [0-6]: "

if "%repo_choice%"=="0" goto :main_menu
if "%repo_choice%"=="1" set "SELECTED=OpenB4"
if "%repo_choice%"=="2" set "SELECTED=OfficialSite"
if "%repo_choice%"=="3" set "SELECTED=CommunityProfiles"
if "%repo_choice%"=="4" set "SELECTED=DiscordBot"
if "%repo_choice%"=="5" set "SELECTED=OfficialProfile"
if "%repo_choice%"=="6" set "SELECTED=TicketBot"
if not defined SELECTED (
    echo Invalid choice.
    pause >nul
    goto :select_repo
)
goto :do_operations

:select_repo
cls
echo ==========================================
echo   I. What repo
echo ==========================================
echo.
echo   [1] OpenB4
echo   [2] Ryause Official Site
echo   [3] Ryause Community Profiles
echo   [4] Ryause Discord Bot
echo   [5] Ryause Official Profile
echo   [6] Ryause Ticket Bot (submodule)
echo.
echo   [0] Back
echo.
set /p "repo_choice=Enter repo number [0-6]: "
if defined repo_choice echo You entered: %repo_choice%
if "%repo_choice%"=="0" goto :main_menu
if "%repo_choice%"=="1" set "SELECTED=OpenB4"
if "%repo_choice%"=="2" set "SELECTED=OfficialSite"
if "%repo_choice%"=="3" set "SELECTED=CommunityProfiles"
if "%repo_choice%"=="4" set "SELECTED=DiscordBot"
if "%repo_choice%"=="5" set "SELECTED=OfficialProfile"
if "%repo_choice%"=="6" set "SELECTED=TicketBot"
if not defined SELECTED (
    echo Invalid choice.
    pause >nul
    goto :select_repo
)
goto :do_operations

:main_menu
cls
echo ==========================================
echo   Git AIO - All In One Git helper
echo ==========================================
echo.
echo   I. What repo
echo   [1] OpenB4
echo   [2] Ryause Official Site
echo   [3] All sub repos
echo.
echo   II. What To Do?
echo   [1] Commit
echo   [2] Push
echo   [3] ALL (do all)
echo.
echo   [0] Exit
echo.
set /p "main_choice=Enter choice [0-3]: "
if defined main_choice echo You entered: %main_choice%
if "%main_choice%"=="0" exit /b 0
if "%main_choice%"=="1" goto :select_repo
if "%main_choice%"=="2" goto :push_all_direct
if "%main_choice%"=="3" goto :all_ops
echo Invalid choice.
pause >nul
goto :main_menu

:push_all_direct
cls
echo ==========================================
echo   Pushing all repos
echo ==========================================
echo.
echo [OpenB4] Skipped (per instructions)
echo.
echo [Ryause Official Site]
call :check_status "..\Ryause Official Site"
if defined HAS_CHANGES (
    call :do_commit "..\Ryause Official Site" "OfficialSite"
)
call :check_up_to_date "..\Ryause Official Site"
call :do_push "..\Ryause Official Site"
echo.
echo [Ryause Community Profiles]
call :check_status "..\Ryause Community Profiles"
if defined HAS_CHANGES (
    call :do_commit "..\Ryause Community Profiles" "CommunityProfiles"
)
call :check_up_to_date "..\Ryause Community Profiles"
call :do_push "..\Ryause Community Profiles"
echo.
echo [Ryause Discord Bot]
call :check_status "..\Ryause Discord Bot"
if defined HAS_CHANGES (
    call :do_commit "..\Ryause Discord Bot" "DiscordBot"
)
call :check_up_to_date "..\Ryause Discord Bot"
call :do_push "..\Ryause Discord Bot"
echo.
echo [Ryause Official Profile]
call :check_status "..\Ryause Official Profile"
if defined HAS_CHANGES (
    call :do_commit "..\Ryause Official Profile" "OfficialProfile"
)
call :check_up_to_date "..\Ryause Official Profile"
call :do_push "..\Ryause Official Profile"
echo.
echo [Ryause Ticket Bot]
call :check_status "..\Ryause\Ticket\Bot"
if defined HAS_CHANGES (
    call :do_commit "..\Ryause\Ticket\Bot" "TicketBot"
)
call :check_up_to_date "..\Ryause\Ticket\Bot"
call :do_push "..\Ryause\Ticket\Bot"
echo.
echo All repos processed.
pause >nul
goto :main_menu

:all_ops
cls
echo ==========================================
echo   ALL operations on all repos
echo ==========================================
echo.
echo [1] Commit all repos
set /p "choice=Proceed with committing all? [y/n]: "
if /i "%choice%"=="y" (
    for %%R in ("%REPO_OPENB4%" "%REPO_OFFICIAL_SITE%" "%REPO_COMMUNITY_PROFILES%" "%REPO_DISCORD_BOT%" "%REPO_OFFICIAL_PROFILE%" "%REPO_TICKET_BOT%") do (
        if exist "%%~R\.git" (
            echo.
            echo Processing %%~nX...
            call :check_status "%%~R"
            if defined HAS_CHANGES (
                echo Commit comments:
                set /p "COMMENTS="
                if defined COMMENTS (
                    git commit -m "%COMMENTS%"
                    echo %%~nX: Committed.
                ) else (
                    echo %%~nX: Cancelled.
                )
            ) else (
                echo %%~nX: Not a git repo.
            )
        ) else (
            echo %%~nX: Not found.
        )
    )
) else (
    echo Cancelled.
)

echo.
echo [2] Push all repos
set /p "choice=Proceed with pushing all? [y/n]: "
if /i "%choice%"=="y" (
    for %%R in ("%REPO_OPENB4%" "%REPO_OFFICICAL_SITE%" "%REPO_COMMUNITY_PROFILES%" "%REPO_DISCORD_BOT%" "%REPO_OFFICIAL_PROFILE%" "%REPO_TICKET_BOT%") do (
        if exist "%%~R\.git" (
            echo.
            echo Processing %%~nX...
            call :check_up_to_date "%%~R"
            call :do_push "%%~R"
        ) else (
            echo %%~nX: Not found.
        )
    )
) else (
    echo Cancelled.
)

pause >nul
goto :main_menu

:: --- helpers ----------------------------------------------------
:check_status
pushd "%~1" >nul 2>&1
if errorlevel 1 (exit /b 1)
for /f "usebackq tokens=*" %%i in (`git status --porcelain 2^&1`) do set "HAS_CHANGES=1" & goto :has_changes_found
set "HAS_CHANGES="
goto :eof
:has_changes_found
popd
exit /b 0

:check_up_to_date
pushd "%~1" >nul 2>&1
if errorlevel 1 (exit /b 1)
for /f "usebackq" %%a in (`git rev-parse HEAD 2^&1`) do set "LOCAL=%%a"
for /f "usebackq" %%a in (`git rev-parse @{u} 2^&1`) do set "REMOTE=%%a"
popd
exit /b 0

:do_commit
pushd "%~1" >nul 2>&1
echo Commit comments:
set /p "COMMENTS="
if defined COMMENTS (
    git commit -m "%COMMENTS%"
    echo Committed.
) else (
    echo Cancelled.
)
popd
exit /b 0

:do_push
pushd "%~1" >nul 2>&1
for /f "usebackq" %%a in (`git log --oneline @{u}..HEAD 2^&1 2>nul`) do set "AHEAD=%%a"
for /f "usebackq" %%a in (`git log --oneline HEAD..@{u} 2^&1 2>nul`) do set "BEHIND=%%a"
if defined AHEAD (
    echo Pushing...
    git push
    echo Push successful.
) else (
    echo Already up-to-date.
)
popd
exit /b 0

:all_ops
cls
echo ==========================================
echo   ALL operations on all repos
echo ==========================================
echo.
echo [1] Commit all repos
set /p "choice=Proceed with committing all? [y/n]: "
if /i "%choice%"=="y" (
    for %%R in ("%REPO_OPENB4%" "%REPO_OFFICIAL_SITE%" "%REPO_COMMUNITY_PROFILES%" "%REPO_DISCORD_BOT%" "%REPO_OFFICIAL_PROFILE%" "%REPO_TICKET_BOT%") do (
        if exist "%%~R\.git" (
            echo.
            echo Processing %%~nX...
            call :check_status "%%~R"
            if defined HAS_CHANGES (
                echo Commit comments:
                set /p "COMMENTS="
                if defined COMMENTS (
                    git commit -m "%COMMENTS%"
                    echo %%~nX: Committed.
                ) else (
                    echo %%~nX: Cancelled.
                )
            ) else (
                echo %%~nX: Not a git repo.
            )
        ) else (
            echo %%~nX: Not found.
        )
    )
) else (
    echo Cancelled.
)

echo.
echo [2] Push all repos
set /p "choice=Proceed with pushing all? [y/n]: "
if /i "%choice%"=="y" (
    for %%R in ("%REPO_OPENB4%" "%REPO_OFFICICAL_SITE%" "%REPO_COMMUNITY_PROFILES%" "%REPO_DISCORD_BOT%" "%REPO_OFFICIAL_PROFILE%" "%REPO_TICKET_BOT%") do (
        if exist "%%~R\.git" (
            echo.
            echo Processing %%~nX...
            call :check_up_to_date "%%~R"
            call :do_push "%%~R"
        ) else (
            echo %%~nX: Not found.
        )
    )
) else (
    echo Cancelled.
)

pause >nul
goto :main_menu

:main_menu
cls
echo ==========================================
echo   Git AIO - All In One Git helper
echo ==========================================
echo.
echo   I. What repo
echo   [1] OpenB4
echo   [2] Ryause Official Site
echo   [3] All sub repos
echo.
echo   II. What To Do?
echo   [1] Commit
echo   [2] Push
echo   [3] ALL (do all)
echo.
echo   [0] Exit
echo.
set /p "main_choice=Enter choice [0-3]: "
if defined main_choice echo You entered: %main_choice%
if "%main_choice%"=="0" exit /b 0
if "%main_choice%"=="1" goto :select_repo
if "%main_choice%"=="2" goto :push_all_direct
if "%main_choice%"=="3" goto :all_ops
echo Invalid choice.
pause >nul
goto :main_menu