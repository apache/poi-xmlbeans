/*   Copyright 2004 The Apache Software Foundation
 *
 *   Licensed under the Apache License, Version 2.0 (the "License");
 *   you may not use this file except in compliance with the License.
 *   You may obtain a copy of the License at
 *
 *       http://www.apache.org/licenses/LICENSE-2.0
 *
 *   Unless required by applicable law or agreed to in writing, software
 *   distributed under the License is distributed on an "AS IS" BASIS,
 *   WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *  limitations under the License.
 */

package org.apache.xmlbeans.impl.store;

import org.apache.xmlbeans.QNameSet;
import org.apache.xmlbeans.XmlCursor;
import org.apache.xmlbeans.XmlException;
import org.apache.xmlbeans.XmlObject;
import org.apache.xmlbeans.impl.values.TypeStoreUser;
import org.junit.jupiter.api.Test;
import org.openuri.nameworld.Loc;
import org.openuri.nameworld.NameworldDocument;
import org.openuri.nameworld.NameworldDocument.Nameworld;

import javax.xml.namespace.QName;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The store resumes an indexed walk from the last child it returned, per parent. What that is
 * worth cannot be seen from the outside - the answers are the same either way, only the number of
 * child lists walked differs - so these read the re-seed counter the store keeps.
 *
 * <p>A pass that resumes properly steps over each child about once. A pass that keeps losing its
 * place walks the child list again from the start on every step, which is quadratic.</p>
 */
class NthChildCacheTest {

    private static Nameworld nameworld(int islands, int locations) throws XmlException {
        StringBuilder xml = new StringBuilder("<nameworld xmlns='http://openuri.org/nameworld'>");
        for (int i = 0; i < islands; i++) {
            xml.append("<island targetNamespace='is").append(i).append("'>");
            for (int l = 0; l < locations; l++) {
                xml.append("<location name='loc").append(l).append("'/>");
            }
            xml.append("</island>");
        }
        xml.append("</nameworld>");

        return NameworldDocument.Factory.parse(xml.toString()).getNameworld();
    }

    private static Locale locale(Nameworld world) {
        return ((Xobj) ((TypeStoreUser) world).get_store())._locale;
    }

    /** A nested indexed pass, returning how many children the caches stepped over. */
    private static long stepsForNestedPass(int islands, int locations) throws XmlException {
        Nameworld world = nameworld(islands, locations);
        Locale locale = locale(world);
        locale._nthCacheSteps = 0;

        for (int i = 0; i < islands; i++) {
            Nameworld.Island island = world.getIslandArray(i);

            for (int l = 0; l < locations; l++) {
                Loc location = island.getLocationArray(l);
                assertEquals("loc" + l, location.getName());
            }
        }

        return locale._nthCacheSteps;
    }

    @Test
    void aNestedPassWalksEachChildAboutOnce() throws Exception {
        int islands = 400;
        int locations = 4;

        long steps = stepsForNestedPass(islands, locations);

        // a pass that keeps its place steps over each child about once: islands * locations,
        // plus the islands themselves. Losing the outer position makes the outer walk quadratic.
        long walked = (long) islands * locations + islands;

        assertTrue(steps <= 4 * walked,
            "expected about " + walked + " steps, got " + steps);
    }

    @Test
    void theWalkGrowsWithTheWorkNotWithItsSquare() throws Exception {
        // twice the islands is twice the parents, so twice the re-seeds - not four times
        long small = stepsForNestedPass(200, 4);
        long large = stepsForNestedPass(400, 4);

        assertTrue(large < small * 3,
            "steps went from " + small + " to " + large + " when the work only doubled");
    }

    @Test
    void deeperNestingStillResumesEachLevel() throws Exception {
        // three levels of parents at once, which is what the cache has to hold
        int islands = 400;
        Nameworld world = nameworld(islands, 6);
        Locale locale = locale(world);
        locale._nthCacheSteps = 0;

        for (int i = 0; i < islands; i++) {
            for (int l = 0; l < 6; l++) {
                assertEquals("loc" + l, world.getIslandArray(i).getLocationArray(l).getName());
            }
        }

        assertTrue(locale._nthCacheSteps <= 4 * ((long) islands * 6 + islands),
            "steps: " + locale._nthCacheSteps);
    }

    @Test
    void aPassThatEditsWhatItReadsKeepsItsPlace() throws Exception {
        int islands = 400;
        Nameworld world = nameworld(islands, 4);
        Locale locale = locale(world);
        locale._nthCacheSteps = 0;

        for (int i = 0; i < islands; i++) {
            Nameworld.Island island = world.getIslandArray(i);
            island.setTargetNamespace("edited" + i);
            island.addNewLocation().setName("added");
            island.getLocationArray(0).setName("first");
        }

        for (Nameworld.Island island : world.getIslandList()) {
            island.removeLocation(0);
            island.getLocationArray(0).setName("second");
        }

        assertEquals("edited399", world.getIslandArray(islands - 1).getTargetNamespace());
        assertTrue(locale._nthCacheSteps <= 10L * islands, "steps: " + locale._nthCacheSteps);
    }

    @Test
    void aSecondPassDoesNotWalkBackFromTheEndOfTheFirst() throws Exception {
        int islands = 400;
        Nameworld world = nameworld(islands, 1);
        Locale locale = locale(world);
        locale._nthCacheSteps = 0;

        for (int pass = 0; pass < 2; pass++) {
            for (int i = 0; i < islands; i++) {
                assertNotNull(world.getIslandArray(i));
            }
        }

        assertTrue(locale._nthCacheSteps <= 2 * islands + 10, "steps: " + locale._nthCacheSteps);
    }

    @Test
    void lookingForSingleChildrenKeepsThePlaceOfTheOuterLevels() throws Exception {
        int rows = 400;
        StringBuilder xml = new StringBuilder("<r>");
        for (int i = 0; i < rows; i++) {
            xml.append("<a><b><c/></b><b><c/></b><b><c/></b><b><c/></b></a>");
        }
        Xobj r = documentElement(xml.append("</r>").toString());
        Locale locale = r._locale;
        locale._nthCacheSteps = 0;

        for (int i = 0; i < rows; i++) {
            Xobj a = locale.findNthChildElem(r, NAMES[0], null, i);
            for (int j = 0; j < 4; j++) {
                Xobj b = locale.findNthChildElem(a, NAMES[1], null, j);
                assertSame(b._firstChild, locale.findNthChildElem(b, NAMES[2], null, 0));
                assertNull(locale.findNthChildElem(b, NAMES[0], null, 0));
            }
        }

        assertTrue(locale._nthCacheSteps <= 20L * rows, "steps: " + locale._nthCacheSteps);
    }

    @Test
    void insertingAndRemovingInTheMiddleKeepsThePlace() throws Exception {
        int islands = 400;
        Nameworld world = nameworld(islands, 1);
        Locale locale = locale(world);
        world.getIslandArray(islands / 2);
        locale._nthCacheSteps = 0;

        for (int i = 0; i < islands; i++) {
            world.insertNewIsland(islands / 2 + i).setTargetNamespace("new" + i);
        }

        assertEquals("new0", world.getIslandArray(islands / 2).getTargetNamespace());

        for (int i = 0; i < islands; i++) {
            assertEquals("new" + i, world.getIslandArray(islands / 2).getTargetNamespace());
            world.removeIsland(islands / 2);
        }

        for (int i = islands - 1; i >= 0; i--) {
            assertEquals("is" + i, world.getIslandArray(i).getTargetNamespace());
            world.removeIsland(i);
        }

        assertEquals(0, world.sizeOfIslandArray());
        assertTrue(locale._nthCacheSteps <= 10L * islands, "steps: " + locale._nthCacheSteps);
    }

    private static final QName[] NAMES = {new QName("a"), new QName("b"), new QName("c")};

    // the set is compared by identity, so every lookup has to use the same one
    private static final QNameSet A_OR_B = QNameSet.forArray(new QName[] {NAMES[0], NAMES[1]});

    private static Xobj naiveLookup(Xobj parent, QName name, QNameSet set, int n) {
        for (Xobj x = parent._firstChild; x != null; x = x._nextSibling) {
            if (x.isElem()
                && (set != null ? set.contains(x._name) : name == null || name.equals(x._name))
                && n-- == 0) {
                return x;
            }
        }
        return null;
    }

    private static List<Xobj> elements(Xobj root) {
        List<Xobj> found = new ArrayList<>();
        for (Xobj x = root.walk(root, true); x != null; x = x.walk(root, true)) {
            if (x.isElem()) {
                found.add(x);
            }
        }
        return found;
    }

    private static XmlCursor cursorAt(Xobj x) {
        return new Cursor(x, 0);
    }

    private static void lookUp(Random random, Xobj parent) {
        // a name, a set or anything
        int kind = random.nextInt(5);
        QName name = kind < 3 ? NAMES[kind] : null;
        QNameSet set = kind == 3 ? A_OR_B : null;
        int n = random.nextInt(8);

        assertSame(naiveLookup(parent, name, set, n), parent._locale.findNthChildElem(parent, name, set, n));
    }

    private static Xobj documentElement(String xml) throws XmlException {
        return elements((Xobj) ((TypeStoreUser) XmlObject.Factory.parse(xml)).get_store()).get(0);
    }

    @Test
    void anyElementIsNotLookedUpWithThePositionOfAName() throws Exception {
        Xobj r = documentElement("<r><b/><a i='0'/><b/><a i='1'/><b/><a i='2'/></r>");
        Locale locale = r._locale;

        for (int n = 2; n >= 0; n--) {
            Xobj nthA = naiveLookup(r, NAMES[0], null, n);

            for (int i = 1; i < 5; i++) {
                assertSame(nthA, locale.findNthChildElem(r, NAMES[0], null, n));
                assertSame(naiveLookup(r, null, null, i), locale.findNthChildElem(r, null, null, i));
                assertSame(naiveLookup(r, null, A_OR_B, i), locale.findNthChildElem(r, null, A_OR_B, i));
                assertSame(naiveLookup(r, null, null, i), locale.findNthChildElem(r, null, null, i));
            }

            r.remove_element(NAMES[0], n);
            assertNull(nthA._parent);
        }
    }

    @Test
    void aChildThatIsNotThereIsLookedForOnce() throws Exception {
        Xobj r = documentElement("<r><b/><b/><b/><b/></r>");
        Locale locale = r._locale;
        locale._nthCacheSteps = 0;

        for (int i = 0; i < 100; i++) {
            assertNull(locale.findNthChildElem(r, NAMES[0], null, 1));
        }

        assertEquals(4, locale._nthCacheSteps);

        // the first cache is the next one to be used again
        for (String name : new String[] {"x", "y", "z"}) {
            assertNull(locale.findNthChildElem(r, new QName(name), null, 1));
        }

        try (XmlCursor cursor = cursorAt(r)) {
            cursor.toEndToken();
            cursor.insertElement(NAMES[0]);
            cursor.insertElement(NAMES[0]);
        }

        assertSame(r._lastChild, locale.findNthChildElem(r, NAMES[0], null, 1));
    }

    @Test
    void whatHasBeenRemovedIsNotKept() throws Exception {
        for (boolean contents : new boolean[] {true, false}) {
            Xobj r = documentElement("<r><p><a/><a/><a/></p></r>");
            Xobj p = r._firstChild;
            p._locale.findNthChildElem(p, NAMES[0], null, 2);

            try (XmlCursor cursor = cursorAt(contents ? r : p)) {
                if (contents) {
                    cursor.removeXmlContents();
                } else {
                    cursor.removeXml();
                }
            }

            assertNull(p._parent);
            p._locale._nthCacheSteps = 0;
            p._locale.findNthChildElem(p, NAMES[0], null, 2);
            assertEquals(3, p._locale._nthCacheSteps);
        }
    }

    @Test
    void removingAnElementThatIsNotThereFails() throws Exception {
        Xobj r = documentElement("<r><a/></r>");

        assertThrows(IndexOutOfBoundsException.class, () -> r.remove_element(NAMES[0], 1));
        assertThrows(IndexOutOfBoundsException.class, () -> r.remove_element(NAMES[1], 0));
        assertThrows(IndexOutOfBoundsException.class, () -> r.remove_element(A_OR_B, 1));
        assertThrows(IndexOutOfBoundsException.class, () -> r.remove_element((QName) null, 0));
    }

    @Test
    void aParentThatComesBackFromAnotherDocumentStartsAfresh() throws Exception {
        for (boolean contents : new boolean[] {true, false}) {
            Xobj here = ((Xobj) ((TypeStoreUser) XmlObject.Factory.parse("<r><p><a/><a/><a/></p></r>")).get_store());
            Xobj there = ((Xobj) ((TypeStoreUser) XmlObject.Factory.parse("<r/>")).get_store());
            Xobj p = elements(here).get(1);
            Xobj last = p._locale.findNthChildElem(p, NAMES[0], null, 2);

            move(here, there, contents);
            assertSame(there._locale, p._locale);
            try (XmlCursor cursor = cursorAt(p._firstChild)) {
                cursor.insertElement(NAMES[0]);
            }
            move(there, here, contents);

            assertSame(here._locale, p._locale);
            assertSame(last, p._locale.findNthChildElem(p, NAMES[0], null, 3));
        }
    }

    /** Moves all there is in the document element of one document to that of another one. */
    private static void move(Xobj from, Xobj to, boolean contents) {
        try (XmlCursor source = cursorAt(elements(from).get(contents ? 0 : 1));
             XmlCursor target = cursorAt(elements(to).get(0))) {
            target.toEndToken();
            if (contents) {
                source.moveXmlContents(target);
            } else {
                source.moveXml(target);
            }
        }
    }

    @Test
    void theAnswersStayRightWhileTheDocumentsChange() throws Exception {
        String xml = "<r>t<a>x<b/><a/><c/></a><b k='v'/><!--n--><a/>t<c><a/><a/><b/>y</c><b/><a/><?p i?><b/></r>";

        for (int seed = 0; seed < 300; seed++) {
            Random random = new Random(seed);
            Xobj[] roots = new Xobj[2];
            for (int d = 0; d < roots.length; d++) {
                roots[d] = (Xobj) ((TypeStoreUser) XmlObject.Factory.parse(xml)).get_store();
            }

            for (int step = 0; step < 200; step++) {
                List<Xobj> elements = elements(roots[random.nextInt(2)]);
                // the first one is the document element
                Xobj x = elements.get(random.nextInt(elements.size()));
                List<Xobj> others = elements(roots[random.nextInt(2)]);
                Xobj to = others.get(random.nextInt(others.size()));

                try (XmlCursor at = cursorAt(x); XmlCursor there = cursorAt(to)) {
                    boolean top = x == elements.get(0);
                    boolean toTop = to == others.get(0);

                    switch (random.nextInt(9)) {
                        case 0:
                            if (!top) {
                                at.insertElement(NAMES[random.nextInt(3)]);
                            }
                            break;
                        case 1:
                            at.toEndToken();
                            at.insertElement(NAMES[random.nextInt(3)]);
                            break;
                        case 2:
                            if (!top) {
                                at.removeXml();
                            }
                            break;
                        case 3:
                            at.setName(NAMES[random.nextInt(3)]);
                            break;
                        case 4:
                            if (!top && !toTop) {
                                at.moveXml(there);
                            }
                            break;
                        case 5:
                            if (elements.size() < 60 && !toTop) {
                                at.copyXml(there);
                            }
                            break;
                        case 6:
                            if (!toTop) {
                                at.moveXmlContents(there);
                            }
                            break;
                        case 7:
                            at.toFirstContentToken();
                            at.insertChars("z");
                            break;
                        default:
                            at.toFirstContentToken();
                            at.insertComment("z");
                    }
                }

                for (Xobj root : roots) {
                    List<Xobj> parents = elements(root);
                    for (int i = 0; i < 4; i++) {
                        lookUp(random, parents.get(random.nextInt(Math.min(4, parents.size()))));
                    }
                }
            }
        }
    }
}
