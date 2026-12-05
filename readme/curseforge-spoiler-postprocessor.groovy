// CurseForge uses spoiler divs instead of HTML details elements.
// Move each summary before its spoiler so the label remains visible.
import org.jsoup.Jsoup

postprocessor {
    document, output ->
    if (!document.attributes.containsKey('env-curseforge')) {
        return output
    }

    def fragment = Jsoup.parseBodyFragment(output)
    fragment.outputSettings().prettyPrint(false)
    fragment.select('details').each { details ->
        def summary = details.children().find { it.tagName() == 'summary' }
        if (summary) {
            details.before(summary.tagName('p'))
        }
        details.tagName('div').attr('class', 'spoiler').removeAttr('open')
    }
    fragment.body().html()
}
