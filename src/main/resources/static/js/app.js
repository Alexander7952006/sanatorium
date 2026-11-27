// Общие скрипты интерфейса
document.addEventListener('DOMContentLoaded', function () {
    // Показ всплывающих уведомлений (успех / ошибка)
    document.querySelectorAll('.toast').forEach(function (el) {
        new bootstrap.Toast(el).show();
    });

    // Подтверждение опасных действий: <form data-confirm="Текст вопроса">
    document.querySelectorAll('form[data-confirm]').forEach(function (form) {
        form.addEventListener('submit', function (e) {
            if (!window.confirm(form.getAttribute('data-confirm'))) {
                e.preventDefault();
            }
        });
    });

    initDateInputs();
});

/** Слово в нужной форме для числа: 1 ночь, 2 ночи, 5 ночей (11-14 - «ночей»). */
function plural(n, one, few, many) {
    var abs = Math.abs(n) % 100;
    var last = abs % 10;
    if (abs >= 11 && abs <= 14) {
        return many;
    }
    if (last === 1) {
        return one;
    }
    if (last >= 2 && last <= 4) {
        return few;
    }
    return many;
}

/** Дата в формате поля input type="date" (ГГГГ-ММ-ДД) по местному времени. */
function toDateValue(d) {
    var mm = String(d.getMonth() + 1).padStart(2, '0');
    var dd = String(d.getDate()).padStart(2, '0');
    return d.getFullYear() + '-' + mm + '-' + dd;
}

/**
 * Текущее время, округлённое вверх до ближайших :00/:15/:30/:45, в формате поля datetime-local.
 * 10:07 -> 10:15, ровно 10:15:00 -> 10:15, 23:59 -> 00:00 следующего дня.
 */
function nextQuarterValue(now) {
    var d = new Date(now.getTime());
    var exact = d.getMinutes() % 15 === 0 && d.getSeconds() === 0 && d.getMilliseconds() === 0;
    var add = exact ? 0 : 15 - d.getMinutes() % 15;
    d.setSeconds(0, 0);
    d.setMinutes(d.getMinutes() + add);
    var hh = String(d.getHours()).padStart(2, '0');
    var mi = String(d.getMinutes()).padStart(2, '0');
    return toDateValue(d) + 'T' + hh + ':' + mi;
}

/** Дата из значения поля input type="date". */
function fromDateValue(value) {
    var p = value.split('-');
    return new Date(Number(p[0]), Number(p[1]) - 1, Number(p[2]));
}

/**
 * Удобный ввод дат.
 * data-min-today      - в календаре нельзя выбрать день раньше сегодняшнего;
 * data-min-now        - для даты и времени: нельзя выбрать прошедшее время; min округляется вверх
 *                       до :00/:15/:30/:45, чтобы шаг 15 минут (step=900) отсчитывался от целых четвертей часа;
 * data-date-to="id"   - у поля «с»: поле «по» не раньше следующего дня и подставляется само;
 * data-nights="id"    - у поля «с»: элемент, где показывается срок проживания.
 * min у поля «по» меняется только при загрузке страницы и при изменении поля «с», но не во время
 * ввода в само поле «по»: когда дату набирают с клавиатуры, браузер меняет значение уже на первой
 * цифре года, а присвоение min заставляет его перерисовать поле и сбросить недонабранную дату.
 * Проверка на сервере остаётся главной, это только подсказки в браузере.
 */
function initDateInputs() {
    var today = toDateValue(new Date());

    document.querySelectorAll('input[type=date][data-min-today]').forEach(function (input) {
        input.min = today;
    });

    document.querySelectorAll('input[type=datetime-local][data-min-now]').forEach(function (input) {
        var minValue = nextQuarterValue(new Date());
        // При редактировании старой записи значение может быть раньше min - тогда min не ставим,
        // чтобы браузер не подсвечивал сохранённое время как ошибку
        if (input.value && input.value < minValue) {
            return;
        }
        input.min = minValue;
    });

    document.querySelectorAll('input[type=date][data-date-to]').forEach(function (fromInput) {
        var toInput = document.getElementById(fromInput.getAttribute('data-date-to'));
        if (!toInput) {
            return;
        }
        var nightsEl = fromInput.hasAttribute('data-nights')
            ? document.getElementById(fromInput.getAttribute('data-nights'))
            : null;
        // Исходный текст подсказки - возвращается, когда срок посчитать нельзя
        var nightsDefault = nightsEl ? nightsEl.textContent : '';

        // Только при загрузке страницы и при изменении поля «с»: ограничение min у поля «по»
        // и автоподстановка следующего дня
        function updateMin(autoFill) {
            if (!fromInput.value) {
                return;
            }
            var next = fromDateValue(fromInput.value);
            next.setDate(next.getDate() + 1);
            var nextValue = toDateValue(next);
            if (toInput.min !== nextValue) {
                toInput.min = nextValue;
            }
            if (autoFill && (!toInput.value || toInput.value <= fromInput.value)) {
                toInput.value = nextValue;
            }
        }

        // Подсказка «Срок проживания» - пересчитывается при любом изменении обоих полей
        function updateNights() {
            if (!nightsEl) {
                return;
            }
            nightsEl.textContent = nightsDefault;
            if (!fromInput.value) {
                return;
            }
            if (!toInput.value) {
                nightsEl.textContent = 'Выберите дату выезда.';
            } else if (toInput.value <= fromInput.value) {
                nightsEl.textContent = 'Дата выезда должна быть позже даты заезда.';
            } else {
                var nights = Math.round((fromDateValue(toInput.value) - fromDateValue(fromInput.value)) / 86400000);
                nightsEl.textContent = 'Срок проживания: ' + nights + ' ' + plural(nights, 'ночь', 'ночи', 'ночей') + '.';
            }
        }

        fromInput.addEventListener('change', function () {
            updateMin(true);
            updateNights();
        });
        // Поле «по» само себя не меняет (ни min, ни value), только подсказку
        toInput.addEventListener('change', updateNights);
        toInput.addEventListener('input', updateNights);
        updateMin(false);
        updateNights();
    });
}
