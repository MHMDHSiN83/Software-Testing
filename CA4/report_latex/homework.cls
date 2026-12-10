\NeedsTeXFormat{LaTeX2e}
\LoadClassWithOptions{article}
\ProvidesClass{homework}[2014/12/16 Class file for homework assignments]

% ----- Options ---------------------------------------------------------------
\newcommand\@opanon{0}
\DeclareOption{anonymous}{\renewcommand\@opanon{1}}
\newcommand\@opnewpage{0}
\DeclareOption{newpage}{\renewcommand\@opnewpage{1}}
\newcommand\@oplargemargins{0}
\DeclareOption{largemargins}{\renewcommand\@oplargemargins{1}}
\ProcessOptions

% ----- Packages --------------------------------------------------------------
% Better fonts with accents
\RequirePackage[T1]{fontenc}
\RequirePackage{xcolor}
\definecolor{ink}{HTML}{111111}
\definecolor{subink}{HTML}{333333}
\definecolor{rulegray}{HTML}{B0B7C3}
\definecolor{rowtint}{HTML}{F7F8FA}
\definecolor{headertint}{HTML}{ECEFF3}
\definecolor{bordergray}{HTML}{D0D5DD}
\RequirePackage[a4paper, portrait, margin=1.8cm]{geometry}
\RequirePackage{tikz}
\usetikzlibrary{arrows.meta, positioning, shapes.geometric, angles, quotes, intersections}
\RequirePackage{array}
\RequirePackage{titlesec}
\RequirePackage[most]{tcolorbox}
% Required for starred commands
\RequirePackage{suffix}

% Math symbols
\RequirePackage{amsmath}
\RequirePackage{amsfonts}
\RequirePackage{amsthm}
\RequirePackage{amssymb}
\RequirePackage{centernot}
\usepackage{slashed}
% Nice lists
\RequirePackage{enumerate}
\RequirePackage{enumitem}

% Nice images, figures, and listings
\RequirePackage{graphicx}
\RequirePackage{grffile}
\RequirePackage[all]{xy}
\RequirePackage{wrapfig}
\RequirePackage{fancyvrb}
\RequirePackage{listings}
\RequirePackage{float}
\RequirePackage{booktabs}
\RequirePackage[english]{babel}
\RequirePackage{placeins}
\RequirePackage{subfiles}
\RequirePackage{trimclip}
\RequirePackage{pgfplots}
\RequirePackage{colortbl}

% Conditionals
\RequirePackage{ifthen}

% Header & Page Setup
\RequirePackage{fancyhdr}
\ifthenelse{\equal{\@oplargemargins}{1}}{}{\RequirePackage{fullpage}}

% Links
\RequirePackage{hyperref}

\hypersetup{
    colorlinks=true,
    linkcolor={cyan},
    linkbordercolor={white},
    urlcolor={cyan},
}

\newcommand{\RN}[1]{%
  \textup{\uppercase\expandafter{\romannumeral#1}}%
}

% For figure and table names
\RequirePackage[figurename=شکل, tablename=جدول]{caption}

\newcommand\picdims[4][]{%
  \setbox0=\hbox{\includegraphics[#1]{#4}}%
  \clipbox{.5\dimexpr\wd0-#2\relax{} %
           .5\dimexpr\ht0-#3\relax{} %
           .5\dimexpr\wd0-#2\relax{} %
           .5\dimexpr\ht0-#3\relax}{\includegraphics[#1]{#4}}}
% margins configured above
% ----- Questions -------------------------------------------------------------
\newcounter{questionCounter}
\newcounter{partCounter}[questionCounter]

% Prefix for questions
\newcommand{\questiontype}[0]{سؤال}

% Use this if your "written" questions are all under one section
% For example, if the homework handout has Section 5: Written Questions
% and all questions are 5.1, 5.2, 5.3, etc. set this to 5
% Use for 0 no prefix. Redefine as needed per-question.
\newcommand{\writtensection}[0]{0}

% Numbered question
\providecommand{\question}{}
\renewcommand{\question}[0]{%
  % Emit \newpage if option `newpage` is present
  \ifthenelse{\equal{\@opnewpage}{1}}{%
    \newpage
  }{}

  \color{blue}
  % Wrap in minipage so that we don't get a line break anywhere in between
  \begin{minipage}{\linewidth}%
    \stepcounter{questionCounter}%
      \vspace{.2in}%
      \ifx\writtensection\undefined{}
        \noindent{\bf \questiontype\ \arabic{questionCounter}.}%
        \else
          \if\writtensection0
          \noindent{\bf \questiontype\ \arabic{questionCounter}.}%
          \else
          \noindent{\bf \questiontype\ \writtensection.\arabic{questionCounter}}%
        \fi
      \vspace{0.3em} \hrule \vspace{.1in}%
  \end{minipage}
  \color{black}
  \nopagebreak
}

% Named question, takes one argument
\WithSuffix\providecommand\question*{}
\WithSuffix\renewcommand\question*[1]{%
  % Emit \newpage if option `newpage` is present
  \ifthenelse{\equal{\@opnewpage}{1}}{%
    \newpage%
  }{}%
  % Wrap in minipage so that we don't get a line break anywhere in between
  
  \color{blue}
  \begin{minipage}{\linewidth}%
    \addtocounter{questionCounter}{1}%
    \setcounter{partCounter}{0}%
    \vspace{.2in}%
    \noindent{\bf \arabic{questionCounter}. #1}%
    \vspace{0.3em} \hrule \vspace{.1in}%
  \end{minipage}
  \color{black}
  \nopagebreak
}

\renewcommand{\Large}{\fontsize{14pt}{16pt}\selectfont\rmfamily}
\renewcommand{\LARGE}{\fontsize{18pt}{20pt}\selectfont\rmfamily}

\setlength{\parindent}{0pt}

\newcommand{\numtopersian}[1]{%
  \ifcase#1 %
    صفر%
  \or یک%
  \or دو%
  \or سه%
  \or چهار%
  \or پنج%
  \or شش%
  \or هفت%
  \or هشت%
  \or نه%
  \else عدد خارج از محدوده%
  \fi
}

\WithSuffix\providecommand\question#{}{}
\WithSuffix\renewcommand\question#[1]{%
  % Emit \newpage if option `newpage` is present
  \ifthenelse{\equal{\@opnewpage}{1}}{%
    \newpage%
  }{}%
  % Wrap in minipage so that we don't get a line break anywhere in between
  
  \begin{minipage}{\linewidth}%
    \addtocounter{questionCounter}{1}%
    \setcounter{partCounter}{0}%
    \vspace{.2in}%
    \noindent{\underline{\Large \bf سوال  \numtopersian{\value{questionCounter}}}}%
    {\noindent{\Large \bf : (#1 نمره)}}%
  \noindent
    % \vspace{0.3em} \hrule \vspace{.1in}%
  \end{minipage}%
  \nopagebreak
}
\RequirePackage{ragged2e}
\RequirePackage[extrafootnotefeatures]{xepersian}
\settextfont[Path={Fonts/}, BoldFont={XB NiloofarBd.ttf}, BoldItalicFont={XB NiloofarBdIt.ttf}, ItalicFont={XB NiloofarIt.ttf}]{XB Niloofar.ttf}

% Keep standard \section and \subsection for structured reports
\titleformat{\section}
  {\Large\bfseries\color{ink}}
  {\thesection.}{0.5em}{}
  [\vspace{3pt}\color{rulegray}\titlerule]
\titlespacing*{\section}{0pt}{14pt}{8pt}

\titleformat{\subsection}
  {\large\bfseries\color{subink}}
  {\thesubsection}{0.5em}{}
\titlespacing*{\subsection}{0pt}{10pt}{5pt}

\newtcolorbox{notebox}[1][]{
  enhanced,
  breakable,
  colback=rowtint,
  colframe=rowtint,
  borderline east={2pt}{0pt}{subink},
  arc=1.5pt,
  left=10pt,
  right=12pt,
  top=7pt,
  bottom=7pt,
  before skip=8pt,
  after skip=8pt,
  #1
}

% ----- Solution -------------------------------------------------------------
% Prefix for solutions
\newcommand{\solutiontype}[0]{پاسخ}

% Use this if your "written" solutions are all under one section
% For example, if the homework handout has Section 5: Written Solutions
% and all solutions are 5.1, 5.2, 5.3, etc. set this to 5
% Use for 0 no prefix. Redefine as needed per-solution.

% Numbered solution
\providecommand{\solution}{}
\renewcommand{\solution}[0]{%
  % Emit \newpage if option `newpage` is present
  \ifthenelse{\equal{\@opnewpage}{1}}{%
    \newpage
  }{}

  % \color{red}
  \color{blue}
  % Wrap in minipage so that we don't get a line break anywhere in between
  \begin{minipage}{\linewidth}%
      \vspace{.2in}%
      \ifx\writtensection\undefined{}
        \noindent{\bf \solutiontype\ :}%
        \else
          \if\writtensection0
          \noindent{\bf \solutiontype\ :}%
          \else
          \noindent{\bf \solutiontype\ \writtensection :}%
        \fi
  \end{minipage}
  \color{black}
  \nopagebreak

}

% Named solution, takes one argument
\WithSuffix\providecommand\solution*{}
\WithSuffix\renewcommand\solution*[1]{%
    
  % Emit \newpage if option `newpage` is present
  \ifthenelse{\equal{\@opnewpage}{1}}{%
    \newpage%
  }{}%
  % Wrap in minipage so that we don't get a line break enywhere in between
  
  \color{red}
  \begin{minipage}{\linewidth}%
    \setcounter{partCounter}{0}%
    \vspace{.2in}%
    \noindent{\bf . #1}%
    \vspace{0.3em} \hrule \vspace{.1in}%
  \end{minipage}
  \color{black}
  \nopagebreak

}

% Keep standard \section
% ----- Question Parts --------------------------------------------------------

\newenvironment{alphaparts}[0]{%
  \begin{enumerate}[label=\textbf{(\alph*)}]%
}{\end{enumerate}}

\newenvironment{arabicparts}[0]{%
  \begin{enumerate}[label=\textbf{\arabic{questionCounter}.\arabic*})]%
}{\end{enumerate}}

\newcommand{\questionpart}[0]{\item}

% ----- Answer Box ------------------------------------------------------------

\newcommand{\answerbox}[1]{%
\begin{framed}
\vspace{#1}
\end{framed}}

% ----- Answer ExternalLink ------------------------------------------------------------

\newcommand{\ExternalLink}{%
    \tikz[x=1.2ex, y=1.2ex, baseline=-0.05ex]{% 
        \begin{scope}[x=1ex, y=1ex]
            \clip (-0.1,-0.1) 
                --++ (-0, 1.2) 
                --++ (0.6, 0) 
                --++ (0, -0.6) 
                --++ (0.6, 0) 
                --++ (0, -1);
            \path[draw, 
                line width = 0.5, 
                rounded corners=0.5] 
                (0,0) rectangle (1,1);
        \end{scope}
        \path[draw, line width = 0.5] (0.5, 0.5) 
            -- (1, 1);
        \path[draw, line width = 0.5] (0.6, 1) 
            -- (1, 1) -- (1, 0.6);
        }
    }

% ----- Page Setup ------------------------------------------------------------

% Use block style paragraphs
% \setlength{\parindent}{0pt}
\setlength{\parskip}{5pt plus 1pt}

\def\indented#1{\list{}{}\item[]}
\let\indented=\endlist

% ----- Title & Header --------------------------------------------------------
\pagestyle{empty}
\pagestyle{fancy}

%\if\@opanon%
\ifthenelse{\equal{\@opanon}{0}}{%
  \newcommand{\makeheader}[0]{%
    % Setup header
    \setlength{\headheight}{15.2pt}
    \setlength{\headsep}{0.2in}
    \lhead{\eventclass{}}%
    \rhead{\eventtype{} \eventnum{}}%

    % Setup hrule in header
    \renewcommand{\headrulewidth}{0pt}
    \headrule{}

    % Don't put header on first page
    \thispagestyle{plain}

    \noindent
    \begin{minipage}{0.2\linewidth}%
        \picdims[width=\linewidth]{\linewidth}{5cm}{Background/eng_logo}
    \end{minipage}%
    \begin{minipage}{0.59\linewidth}%
      \centering
      
      {به نام خدا}
      
      \vspace{2mm}
    
      {\LARGE  \eventclass{} - \eventsemester{}}
    
      \vspace{4mm}
    
      {\eventtype{} \eventnum{}}
      \vspace{2mm}
    
      {\eventcntrbs{}}
    \end{minipage}%
    \begin{minipage}{0.2\linewidth}%
        \picdims[width=0.85\linewidth]{\linewidth}{5cm}{Background/utlogo}
    \end{minipage}
    \vspace{0.3em} \hrule \vspace{.1in}%

    \renewcommand{\headrulewidth}{0.4pt}
  }

}%

{%
    \renewcommand{\figurename}{شکل}
    
}

% ----- For usage with pandoc converted documents -----------------------------

\providecommand{\tightlist}{%
  \setlength{\itemsep}{0pt}\setlength{\parskip}{0pt}}

% -----------------------------------------------------------------------------
