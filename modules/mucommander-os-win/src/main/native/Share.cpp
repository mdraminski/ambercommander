/*
 * This file is part of AmberCommander, https://ambercommander.eu/
 * Copyright (C) 2026 Michal Draminski (original AmberCommander contributions)
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

#include <windows.h>
#include <shobjidl_core.h>
#include <winrt/Windows.Foundation.h>
#include <winrt/Windows.Foundation.Collections.h>
#include <winrt/Windows.ApplicationModel.DataTransfer.h>
#include <winrt/Windows.Storage.h>
#include <future>
#include <vector>
#include <string>

using namespace winrt;
using namespace Windows::ApplicationModel::DataTransfer;
using namespace Windows::Storage;

// StorageFile's async operation must not be synchronously awaited in the UI apartment.
static std::vector<IStorageItem> readFiles() {
    init_apartment(apartment_type::multi_threaded);
    std::vector<IStorageItem> files;
    auto input = GetStdHandle(STD_INPUT_HANDLE);
    auto read = [input](void* data, DWORD size) {
        while (size) {
            DWORD n = 0;
            if (!ReadFile(input, data, size, &n, nullptr) || !n)
                throw hresult_invalid_argument();
            size -= n;
            data = static_cast<char*>(data) + n;
        }
    };
    for (;;) {
        DWORD length;
        read(&length, sizeof(length));
        if (!length) break;
        if (length > 32767) throw hresult_invalid_argument();
        std::wstring path(length, L'\0');
        read(path.data(), length * sizeof(wchar_t));
        files.push_back(StorageFile::GetFileFromPathAsync(path).get());
    }
    if (files.empty()) throw hresult_invalid_argument();
    return files;
}

int WINAPI wWinMain(HINSTANCE, HINSTANCE, PWSTR, int) {
    try {
        init_apartment(apartment_type::single_threaded);
        auto files = std::async(std::launch::async, readFiles).get();
        // WinRT requires an HWND belonging to this STA. Keep it off the taskbar.
        POINT pt{};
        GetCursorPos(&pt);
        HWND owner = CreateWindowExW(WS_EX_TOOLWINDOW, L"STATIC", L"AmberCommander",
            WS_POPUP, pt.x, pt.y, 1, 1, nullptr, nullptr, GetModuleHandle(nullptr), nullptr);
        if (!owner) throw_last_error();
        auto interop = get_activation_factory<DataTransferManager, IDataTransferManagerInterop>();
        DataTransferManager manager{nullptr};
        check_hresult(interop->GetForWindow(owner, guid_of<DataTransferManager>(), put_abi(manager)));
        auto handler = manager.DataRequested([owner, files](auto const&, DataRequestedEventArgs const& args) {
            try {
                auto data = args.Request().Data();
                data.Properties().Title(files.size() == 1 ? files.front().Name() : hstring(L"AmberCommander"));
                data.SetStorageItems(files, true);
                data.ShareCanceled([owner](auto const&, auto const&) { PostMessage(owner, WM_APP, 0, 0); });
                data.ShareCompleted([owner](auto const&, auto const&) { PostMessage(owner, WM_APP, 1, 0); });
                KillTimer(owner, 1);
                SetTimer(owner, 2, 200, nullptr);
            } catch (...) {
                PostMessage(owner, WM_APP, 2, 0);
            }
        });
        ShowWindow(owner, SW_SHOW);
        SetForegroundWindow(owner);
        SetTimer(owner, 1, 15000, nullptr);
        check_hresult(interop->ShowShareUIForWindow(owner));
        MSG msg{};
        int result = 2;
        HWND sheet = nullptr;
        auto started = GetTickCount64();
        while (GetMessage(&msg, nullptr, 0, 0) > 0) {
            if (msg.hwnd == owner && msg.message == WM_APP) {
                result = static_cast<int>(msg.wParam);
                break;
            }
            // Some shell versions omit ShareCanceled when the sheet has no targets.
            if (msg.hwnd == owner && msg.message == WM_TIMER) {
                if (msg.wParam == 1 || GetTickCount64() - started > 300000) break;
                HWND foreground = GetForegroundWindow();
                if (!sheet && foreground && foreground != owner) {
                    wchar_t name[128]{};
                    GetClassNameW(foreground, name, 128);
                    if (wcscmp(name, L"ApplicationFrameWindow") == 0 ||
                        wcscmp(name, L"Windows.UI.Core.CoreWindow") == 0)
                        sheet = foreground;
                }
                if (sheet && (!IsWindowVisible(sheet) || foreground == owner)) {
                    result = 0;
                    break;
                }
            }
            TranslateMessage(&msg);
            DispatchMessage(&msg);
        }
        manager.DataRequested(handler);
        DestroyWindow(owner);
        return result;
    } catch (...) {
        return to_hresult();
    }
}
