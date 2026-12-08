package com.earth2me.essentials;

import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BookMeta;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class MetaItemStackTest {
    private Essentials ess;
    private ServerMock server;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        Essentials.TESTING = true;
        ess = MockBukkit.load(Essentials.class);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    private MetaItemStack parseMeta(final String... meta) throws Exception {
        final String[] args = new String[meta.length + 2];
        args[0] = "written_book";
        args[1] = "1";
        System.arraycopy(meta, 0, args, 2, meta.length);
        final MetaItemStack metaStack = new MetaItemStack(new ItemStack(Material.WRITTEN_BOOK));
        metaStack.parseStringMeta(null, false, args, 2, ess);
        return metaStack;
    }

    @Test
    public void testAuthorRoundTripPreservesSpaces() throws Exception {
        final ItemStack book = new ItemStack(Material.WRITTEN_BOOK);
        final BookMeta bookMeta = (BookMeta) book.getItemMeta();
        bookMeta.setAuthor("Test Author");
        book.setItemMeta(bookMeta);

        final String[] serialized = ess.getItemDb().serialize(book).split(" ");
        final MetaItemStack metaStack = new MetaItemStack(new ItemStack(Material.WRITTEN_BOOK));
        metaStack.parseStringMeta(null, false, serialized, 2, ess);

        assertEquals("Test Author", ((BookMeta) metaStack.getItemStack().getItemMeta()).getAuthor());
    }

    @Test
    public void testAuthorEscapedUnderscoreIsPreserved() throws Exception {
        final BookMeta meta = (BookMeta) parseMeta("author:test\\_author").getItemStack().getItemMeta();
        assertEquals("test_author", meta.getAuthor());
    }
}
