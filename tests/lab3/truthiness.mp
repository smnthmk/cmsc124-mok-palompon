!true <>                 ^^ expect: false
!false <>                ^^ expect: true
!nil <>                  ^^ expect: true
!0 <>                    ^^ expect: false
!"" <>                   ^^ expect: false
!"whatawhat" <>          ^^ expect: false
false and (1 / 0) <>     ^^ expect: false
true or (1 / 0) <>       ^^ expect: true
nil or "nicenicenice" <>     ^^ expect: nicenicenice