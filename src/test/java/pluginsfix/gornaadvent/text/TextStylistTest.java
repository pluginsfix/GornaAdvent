package pluginsfix.gornaadvent.text;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

final class TextStylistTest {

    @Test
    void rendersCanonicalHexWithoutItalic() {
        Component component = TextStylist.render("&#FFFF00▶ &f&oДень 1");
        assertThat(component.decoration(TextDecoration.ITALIC)).isEqualTo(TextDecoration.State.FALSE);
        assertThat(TextStylist.stripFormatting("&#FB8808▶ &fОшибка")).isEqualTo("▶ Ошибка");
    }
}
