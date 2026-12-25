#include "XmlReader.h"

namespace
{
constexpr int maxDepth{16};
constexpr std::string_view spaces{" \t\r\n"};

void appendUtf8(std::string &out, unsigned long c)
{
    if (c < 0x80)
    {
        out += static_cast<char>(c);
    }
    else if (c < 0x800)
    {
        out += static_cast<char>(0xC0 | c >> 6);
        out += static_cast<char>(0x80 | (c & 0x3F));
    }
    else if (c < 0x10000)
    {
        out += static_cast<char>(0xE0 | c >> 12);
        out += static_cast<char>(0x80 | (c >> 6 & 0x3F));
        out += static_cast<char>(0x80 | (c & 0x3F));
    }
    else if (c < 0x110000)
    {
        out += static_cast<char>(0xF0 | c >> 18);
        out += static_cast<char>(0x80 | (c >> 12 & 0x3F));
        out += static_cast<char>(0x80 | (c >> 6 & 0x3F));
        out += static_cast<char>(0x80 | (c & 0x3F));
    }
}

std::string decodeEntities(std::string_view raw)
{
    static const std::map<std::string, char, std::less<>> named{
        {"amp", '&'}, {"lt", '<'}, {"gt", '>'}, {"quot", '"'}, {"apos", '\''}};
    std::string out;

    while (!raw.empty())
    {
        const auto end = raw.front() == '&' ? raw.find(';') : std::string_view::npos;

        if (end == std::string_view::npos)
        {
            out += raw.front();
            raw.remove_prefix(1);
            continue;
        }

        const std::string entity(raw.substr(1, end - 1));

        if (const auto it = named.find(entity); it != named.end())
        {
            out += it->second;
        }
        else if (entity.size() > 1 && entity[0] == '#')
        {
            const bool hex = entity[1] == 'x' || entity[1] == 'X';
            appendUtf8(out, std::strtoul(entity.c_str() + (hex ? 2 : 1), nullptr, hex ? 16 : 10));
        }

        raw.remove_prefix(end + 1);
    }

    return out;
}

class Reader
{
  public:
    explicit Reader(std::string_view text) : rest(text) {}

    std::unique_ptr<juce::XmlElement> readElement(int depth = 0)
    {
        if (depth > maxDepth || !skipToTag() || !take("<"))
        {
            return nullptr;
        }

        const auto name = takeName();

        if (name.empty())
        {
            return nullptr;
        }

        auto element = std::make_unique<juce::XmlElement>(std::string(name));

        for (skipSpaces(); !take(">"); skipSpaces())
        {
            if (take("/>"))
            {
                return element;
            }

            const auto key = takeName();
            skipSpaces();

            if (key.empty() || !take("="))
            {
                return nullptr;
            }

            skipSpaces();

            if (rest.empty() || (rest.front() != '"' && rest.front() != '\''))
            {
                return nullptr;
            }

            const auto end = rest.find(rest.front(), 1);

            if (end == std::string_view::npos)
            {
                return nullptr;
            }

            element->setAttribute(std::string(key), decodeEntities(rest.substr(1, end - 1)));
            rest.remove_prefix(end + 1);
        }

        while (skipToTag())
        {
            if (take("</"))
            {
                const bool matches = takeName() == name;
                skipSpaces();
                return matches && take(">") ? std::move(element) : nullptr;
            }

            auto child = readElement(depth + 1);

            if (!child)
            {
                return nullptr;
            }

            element->addChildElement(child.release());
        }

        return nullptr;
    }

  private:
    bool take(std::string_view token)
    {
        if (rest.substr(0, token.size()) != token)
        {
            return false;
        }

        rest.remove_prefix(token.size());
        return true;
    }

    std::string_view takeName()
    {
        const auto name = rest.substr(0, rest.find_first_of(" \t\r\n=/><\"'"));
        rest.remove_prefix(name.size());
        return name;
    }

    void skipSpaces()
    {
        rest.remove_prefix(std::min(rest.find_first_not_of(spaces), rest.size()));
    }

    bool skipPast(std::string_view token)
    {
        const auto at = rest.find(token);
        rest.remove_prefix(at == std::string_view::npos ? rest.size() : at + token.size());
        return !rest.empty();
    }

    // over text, the <?xml?> line and comments
    bool skipToTag()
    {
        for (;;)
        {
            rest.remove_prefix(std::min(rest.find('<'), rest.size()));

            if (take("<?"))
            {
                skipPast("?>");
            }
            else if (take("<!--"))
            {
                skipPast("-->");
            }
            else
            {
                return !rest.empty();
            }
        }
    }

    std::string_view rest;
};
} // namespace

std::unique_ptr<juce::XmlElement> readXmlText(std::string_view text)
{
    return Reader(text).readElement();
}
