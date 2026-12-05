import org.jsoup.Jsoup

postprocessor {
    document, output ->
    def fragment = Jsoup.parseBodyFragment(output)
    fragment.outputSettings().prettyPrint(false)

    // Remove table column groups, unsupported on CurseForge.
    fragment.select('colgroup').remove()

    // Collapse text whitespace while preserving preformatted content.
    fragment.body().getAllElements().each { element ->
        if (element.tagName() != 'pre' && !element.parents().any { it.tagName() == 'pre' }) {
            element.textNodes().each { text ->
                text.text(text.getWholeText().replaceAll(/\s+/, ' '))
            }
        }
    }
    fragment.body().html()
}
