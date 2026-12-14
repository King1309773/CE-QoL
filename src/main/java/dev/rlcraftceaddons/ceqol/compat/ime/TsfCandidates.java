package dev.rlcraftceaddons.ceqol.compat.ime;

import com.sun.jna.Function;
import com.sun.jna.Memory;
import com.sun.jna.Native;
import com.sun.jna.NativeLibrary;
import com.sun.jna.Pointer;
import com.sun.jna.ptr.IntByReference;
import com.sun.jna.ptr.PointerByReference;
import java.util.ArrayList;
import java.util.List;

/** Reads candidate UI elements published by the existing TSF manager on the client thread. */
final class TsfCandidates {
    private static final int ENUM_UI_ELEMENTS = 7; // ITfUIElementMgr
    private static final int NEXT = 4; // IEnumTfUIElements
    private static final int IS_SHOWN = 6; // ITfUIElement
    private static final int GET_COUNT = 9; // ITfCandidateListUIElement
    private static final int GET_SELECTION = 10;
    private static final int GET_STRING = 11;
    private static final int GET_PAGE_INDEX = 12;
    private static final int GET_CURRENT_PAGE = 14;
    private static final int MAX_PAGES = 256;
    private static final int MAX_CANDIDATE_LENGTH = 1024;

    // The two interface IDs differ only in Data1, defined by msctf.h.
    private final Memory uiManagerId = interfaceId(0xea1ea135);
    private final Memory candidateListId = interfaceId(0xea1ea138);
    private final Memory pages = new Memory(MAX_PAGES * 4);
    private final Function threadManager = function("msctf", "TF_GetThreadMgr");
    private final Function freeString = function("oleaut32", "SysFreeString");
    private final Function stringLength = function("oleaut32", "SysStringLen");

    ImeCandidates currentPage() {
        PointerByReference result = new PointerByReference();
        if (threadManager.invokeInt(new Object[]{result}) != 0 || result.getValue() == null)
            return ImeCandidates.EMPTY;
        Pointer manager = result.getValue();
        try {
            Pointer ui = queryInterface(manager, uiManagerId);
            if (ui == null) return ImeCandidates.EMPTY;
            try {
                result.setValue(null);
                if (call(ui, ENUM_UI_ELEMENTS, result) != 0 || result.getValue() == null) return ImeCandidates.EMPTY;
                return fromEnumerator(result.getValue());
            } finally {
                release(ui);
            }
        } finally {
            release(manager);
        }
    }

    private ImeCandidates fromEnumerator(Pointer enumerator) {
        try {
            PointerByReference result = new PointerByReference();
            IntByReference fetched = new IntByReference();
            for (int index = 0; index < 32; ++index) {
                result.setValue(null);
                if (call(enumerator, NEXT, 1, result, fetched) != 0 || fetched.getValue() != 1
                        || result.getValue() == null) break;
                Pointer element = result.getValue();
                try {
                    Pointer candidates = queryInterface(element, candidateListId);
                    if (candidates != null) {
                        try {
                            ImeCandidates page = readPage(candidates);
                            if (!page.entries.isEmpty()) return page;
                        } finally {
                            release(candidates);
                        }
                    }
                } finally {
                    release(element);
                }
            }
            return ImeCandidates.EMPTY;
        } finally {
            release(enumerator);
        }
    }

    private ImeCandidates readPage(Pointer candidates) {
        IntByReference value = new IntByReference();
        if (call(candidates, IS_SHOWN, value) != 0 || value.getValue() == 0) return ImeCandidates.EMPTY;
        if (call(candidates, GET_COUNT, value) != 0 || value.getValue() <= 0) return ImeCandidates.EMPTY;
        int count = value.getValue();
        if (call(candidates, GET_CURRENT_PAGE, value) != 0) return ImeCandidates.EMPTY;
        int page = value.getValue();
        if (call(candidates, GET_PAGE_INDEX, pages, MAX_PAGES, value) != 0) return ImeCandidates.EMPTY;
        int pageCount = value.getValue();
        if (page < 0 || page >= pageCount || pageCount > MAX_PAGES) return ImeCandidates.EMPTY;
        int first = pages.getInt(page * 4L);
        int end = page + 1 == pageCount ? count : pages.getInt((page + 1L) * 4);
        if (first < 0 || first >= end || end > count) return ImeCandidates.EMPTY;
        end = first + Math.min(end - first, 10);
        int selection = call(candidates, GET_SELECTION, value) == 0 ? value.getValue() : -1;
        List<String> entries = new ArrayList<>(end - first);
        for (int index = first; index < end; ++index) {
            String candidate = readString(candidates, index);
            if (candidate == null) return ImeCandidates.EMPTY;
            entries.add(candidate);
        }
        return new ImeCandidates(entries, selection >= first && selection < end ? selection - first : -1);
    }

    private String readString(Pointer candidates, int index) {
        PointerByReference output = new PointerByReference();
        int status = call(candidates, GET_STRING, index, output);
        Pointer bstr = output.getValue();
        if (bstr == null) return null;
        try {
            int length = stringLength.invokeInt(new Object[]{bstr});
            if (status != 0 || length < 0 || length > MAX_CANDIDATE_LENGTH) return null;
            return new String(bstr.getCharArray(0, length)).replace('\u00a7', '\ufffd');
        } finally {
            freeString.invokeVoid(new Object[]{bstr});
        }
    }

    private static Pointer queryInterface(Pointer object, Pointer id) {
        PointerByReference output = new PointerByReference();
        return call(object, 0, id, output) == 0 ? output.getValue() : null;
    }

    private static void release(Pointer object) { call(object, 2); }

    private static int call(Pointer target, int slot, Object... arguments) {
        Object[] nativeArguments = new Object[arguments.length + 1];
        nativeArguments[0] = target;
        System.arraycopy(arguments, 0, nativeArguments, 1, arguments.length);
        Pointer method = target.getPointer(0).getPointer(slot * (long) Native.POINTER_SIZE);
        return Function.getFunction(method, Function.ALT_CONVENTION).invokeInt(nativeArguments);
    }

    private static Function function(String library, String function) {
        return NativeLibrary.getInstance(library).getFunction(function, Function.ALT_CONVENTION);
    }

    private static Memory interfaceId(int data1) {
        Memory id = new Memory(16);
        id.setInt(0, data1);
        id.setShort(4, (short) 0x19df);
        id.setShort(6, (short) 0x11d7);
        id.write(8, new byte[]{(byte) 0xa6, (byte) 0xd2, 0, 6, 0x5b, (byte) 0x84, 0x43, 0x5c}, 0, 8);
        return id;
    }
}
